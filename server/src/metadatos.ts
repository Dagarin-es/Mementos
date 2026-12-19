// Búsqueda de metadatos: MusicBrainz (datos) + Cover Art Archive (portadas). Sin clave; piden User-Agent propio y 1 petición por segundo.
const UA = "Mementos/0.13 ( https://dagarin.es )";

export interface ReleaseResumen { mbid: string; titulo: string; artista: string; fecha: string; pais: string; pistas: number }
export interface PistaMb { disco: number; pista: number; titulo: string; artista: string }
export interface ReleaseDetalle { mbid: string; album: string; albumArtista: string; anio: string; genero: string; pistas: PistaMb[] }

const credito = (ac: any): string => Array.isArray(ac) ? ac.map((a) => `${a.name ?? a.artist?.name ?? ""}${a.joinphrase ?? ""}`).join("").trim() : "";

export function parseBusqueda(j: any): ReleaseResumen[] {
  return (Array.isArray(j?.releases) ? j.releases : []).map((r: any) => ({
    mbid: String(r.id), titulo: String(r.title ?? ""), artista: credito(r["artist-credit"]), fecha: String(r.date ?? ""), pais: String(r.country ?? ""),
    pistas: Number(r["track-count"]) || 0,
  })).filter((r: ReleaseResumen) => /^[0-9a-f-]{36}$/.test(r.mbid));
}

export function parseRelease(j: any): ReleaseDetalle {
  const generos = [...(j?.genres ?? []), ...(j?.["release-group"]?.genres ?? [])] as { name: string; count?: number }[];
  generos.sort((a, b) => (b.count ?? 0) - (a.count ?? 0));
  const pistas: PistaMb[] = [];
  (j?.media ?? []).forEach((m: any, i: number) => (m.tracks ?? []).forEach((t: any) => pistas.push({
    disco: Number(m.position) || i + 1, pista: Number(t.position ?? t.number) || pistas.length + 1, titulo: String(t.title ?? t.recording?.title ?? ""),
    artista: credito(t["artist-credit"]) || credito(t.recording?.["artist-credit"]),
  })));
  return {
    mbid: String(j?.id ?? ""), album: String(j?.title ?? ""), albumArtista: credito(j?.["artist-credit"]),
    anio: String(j?.date ?? "").slice(0, 4), genero: generos[0]?.name ?? "", pistas,
  };
}

let ultima = 0;
let cola: Promise<unknown> = Promise.resolve();
/** Espacia las peticiones a MusicBrainz: como mucho una cada 1,1 s. */
export function esperarTurno(ms = 1100): Promise<void> {
  const p = cola.then(async () => {
    const espera = ultima + ms - Date.now();
    if (espera > 0) await new Promise((r) => setTimeout(r, espera));
    ultima = Date.now();
  });
  cola = p.catch(() => {});
  return p;
}

async function mb(ruta: string, q: Record<string, string>): Promise<any> {
  await esperarTurno();
  const r = await fetch(`https://musicbrainz.org/ws/2/${ruta}?${new URLSearchParams({ ...q, fmt: "json" })}`, { headers: { "User-Agent": UA, Accept: "application/json" }, signal: AbortSignal.timeout(10_000) });
  if (!r.ok) throw new Error(`MusicBrainz contestó ${r.status}`);
  return r.json();
}

const comillas = (s: string) => s.replace(/["\\]/g, " ").trim();
export async function buscarReleases(artista: string, album: string): Promise<ReleaseResumen[]> {
  const partes = [album && `release:"${comillas(album)}"`, artista && `artist:"${comillas(artista)}"`].filter(Boolean);
  if (partes.length === 0) throw new Error("Falta el álbum o el artista");
  return parseBusqueda(await mb("release", { query: partes.join(" AND "), limit: "8" }));
}
export async function release(mbid: string): Promise<ReleaseDetalle> {
  if (!/^[0-9a-f-]{36}$/.test(mbid)) throw new Error("Identificador no válido");
  return parseRelease(await mb(`release/${mbid}`, { inc: "recordings+artist-credits+genres+release-groups" }));
}
export async function portada(mbid: string): Promise<{ tipo: string; datos: Buffer } | null> {
  if (!/^[0-9a-f-]{36}$/.test(mbid)) throw new Error("Identificador no válido");
  const r = await fetch(`https://coverartarchive.org/release/${mbid}/front-250`, { headers: { "User-Agent": UA }, redirect: "follow", signal: AbortSignal.timeout(10_000) });
  if (!r.ok) return null;
  return { tipo: r.headers.get("content-type") ?? "image/jpeg", datos: Buffer.from(await r.arrayBuffer()) };
}
