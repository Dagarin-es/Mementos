// Letras de canciones: primero las del servidor de música (OpenSubsonic `getLyricsBySongId`) y, si faltan, LRCLIB (gratis, sin clave).
import { subsonicJson } from "./musica.js";

export interface LineaLetra { startMs: number; text: string }
export interface Letra { lineas: LineaLetra[]; sincronizada: boolean; origen: string }

/** Letra en formato LRC («[mm:ss.xx] texto»; admite varias marcas por línea y la etiqueta [offset:], donde un valor positivo adelanta la letra). */
export function parseLrc(texto: string): LineaLetra[] {
  const out: LineaLetra[] = [];
  let offset = 0;
  for (const cruda of texto.split(/\r?\n/)) {
    const marcas = [...cruda.matchAll(/\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]/g)];
    const off = cruda.match(/^\s*\[offset:\s*([+-]?\d+)\s*\]/i);
    if (off) { offset = Number(off[1]); continue; }
    if (marcas.length === 0) continue;
    const txt = cruda.replace(/\[[^\]]*\]/g, "").trim();
    for (const m of marcas) {
      const frac = m[3] ? Number(m[3].padEnd(3, "0").slice(0, 3)) : 0;
      out.push({ startMs: Math.max(0, (Number(m[1]) * 60 + Number(m[2])) * 1000 + frac - offset), text: txt });
    }
  }
  return out.sort((a, b) => a.startMs - b.startMs);
}

/** Letra sin tiempos: una línea por renglón, sin marcas. */
export function letraPlana(texto: string): LineaLetra[] {
  const l = texto.split(/\r?\n/).map((t) => ({ startMs: -1, text: t.trim() })).filter((x, i, a) => x.text !== "" || (i > 0 && a[i - 1].text !== ""));
  while (l.length && l[l.length - 1].text === "") l.pop();
  return l;
}

/** `lyricsList.structuredLyrics` de OpenSubsonic → letra (se prefiere la sincronizada). */
export function letraDeSubsonic(resp: any): Letra | null {
  const lista: any[] = resp?.lyricsList?.structuredLyrics ?? [];
  const elegida = lista.find((x) => x?.synced && x?.line?.length) ?? lista.find((x) => x?.line?.length);
  if (!elegida) return null;
  const off = Number(elegida.offset) || 0;
  const lineas = (elegida.line as any[]).map((l) => ({ startMs: elegida.synced ? Math.max(0, (Number(l.start) || 0) + off) : -1, text: String(l.value ?? "") }));
  return { lineas, sincronizada: !!elegida.synced, origen: "servidor de música" };
}

/** Respuesta de LRCLIB → letra. */
export function letraDeLrclib(j: any): Letra | null {
  if (!j || typeof j !== "object") return null;
  if (typeof j.syncedLyrics === "string" && j.syncedLyrics.trim()) {
    const l = parseLrc(j.syncedLyrics);
    if (l.length) return { lineas: l, sincronizada: true, origen: "LRCLIB" };
  }
  if (typeof j.plainLyrics === "string" && j.plainLyrics.trim()) return { lineas: letraPlana(j.plainLyrics), sincronizada: false, origen: "LRCLIB" };
  return null;
}

const UA = "Mementos/0.13 (https://dagarin.es)";
const cache = new Map<string, Letra | null>();

async function lrclib(c: { titulo: string; artista: string; album: string; segundos: number }, fetcher: typeof fetch): Promise<Letra | null> {
  const get = async (ruta: string, q: Record<string, string>) => {
    const r = await fetcher(`https://lrclib.net/api/${ruta}?${new URLSearchParams(q)}`, { headers: { "User-Agent": UA }, signal: AbortSignal.timeout(8000) });
    return r.ok ? r.json() : null;
  };
  const exacta = letraDeLrclib(await get("get", {
    track_name: c.titulo, artist_name: c.artista, ...(c.album ? { album_name: c.album } : {}), ...(c.segundos > 0 ? { duration: String(Math.round(c.segundos)) } : {}),
  }).catch(() => null));
  if (exacta) return exacta;
  const busq = await get("search", { track_name: c.titulo, artist_name: c.artista }).catch(() => null);
  if (Array.isArray(busq)) for (const j of busq.slice(0, 5)) { const l = letraDeLrclib(j); if (l?.sincronizada) return l; }
  return Array.isArray(busq) ? busq.map(letraDeLrclib).find((l) => l) ?? null : null;
}

export async function letraDe(c: { id: string; titulo: string; artista: string; album: string; segundos: number }, fetcher: typeof fetch = fetch): Promise<Letra | null> {
  if (cache.has(c.id)) return cache.get(c.id)!;
  let l: Letra | null = null;
  try { l = letraDeSubsonic(await subsonicJson("getLyricsBySongId", { id: c.id })); } catch { /* el servidor no la da (versión antigua o sin letra) */ }
  if (!l || !l.sincronizada) {
    const otra = await lrclib(c, fetcher).catch(() => null);
    if (otra && (!l || otra.sincronizada)) l = otra;
  }
  if (cache.size > 500) cache.clear();
  cache.set(c.id, l);
  return l;
}
