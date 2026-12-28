// Los datos de la pantalla Mementos. Las cifras se calculan en el navegador (web/src/mementos/calculo.ts, el mismo código que usa la app).
// Aquí se juntan y se completan con TMDB (géneros, duración, reparto) y con el servidor de música (duración, género, carátula), una sola vez.
import { db } from "./db.js";
import * as diario from "./diario.js";
import * as musica from "./musica.js";
import * as notas from "./notas.js";
import * as store from "./store.js";
import * as libros from "./libros.js";
import { fetchText } from "./net.js";
import { claveCancion, claveEnDisco } from "./casar.js";

const DIA = 86_400_000;

async function guardado<T>(clave: string, caduca: number | ((v: T) => number), pedir: () => Promise<T>): Promise<T | undefined> {
  const f = db.prepare("SELECT json, at FROM extra WHERE clave = ?").get(clave) as { json: string; at: number } | undefined;
  if (f && Date.now() - f.at < (typeof caduca === "number" ? caduca : caduca(JSON.parse(f.json) as T))) return JSON.parse(f.json) as T;
  try {
    const v = await pedir();
    db.prepare("INSERT INTO extra (clave, json, at) VALUES (?,?,?) ON CONFLICT(clave) DO UPDATE SET json = excluded.json, at = excluded.at").run(clave, JSON.stringify(v), Date.now());
    return v;
  } catch {
    return f ? (JSON.parse(f.json) as T) : undefined;
  }
}

export interface ExtraFicha { generos: string[]; duracion: number; reparto: string[]; presupuesto: number; recaudacion: number; tituloOriginal: string }
export function extraDeTmdb(j: any, tipo: "tv" | "movie"): ExtraFicha {
  const cast = (tipo === "tv" ? j.aggregate_credits?.cast : j.credits?.cast) ?? [];
  return {
    generos: (j.genres ?? []).map((g: any) => String(g.name)).filter(Boolean),
    duracion: Number(tipo === "movie" ? j.runtime : j.episode_run_time?.[0] ?? j.last_episode_to_air?.runtime) || 0,
    reparto: (cast as any[]).slice(0, 8).map((c) => String(c.name)),
    presupuesto: Number(j.budget) || 0, recaudacion: Number(j.revenue) || 0,
    tituloOriginal: String((tipo === "tv" ? j.original_name : j.original_title) ?? ""),
  };
}
const temporada = (id: number, n: number) => guardado(`temp:${id}:${n}`, 7 * DIA, async () =>
  (((await diario.tmdb(`/tv/${id}/season/${n}`)).episodes ?? []) as any[]).map((e) => ({ n: Number(e.episode_number), fecha: String(e.air_date ?? ""), min: Number(e.runtime) || 0 })));

interface Cancion { id?: string; segundos: number; genero: string; album: string; caratula: string }
async function cancion(id: string): Promise<Cancion | undefined> {
  return guardado(`cancion:${id}`, 90 * DIA, async () => {
    const r = await musica.biblioteca("getSong", { id }, undefined, true);
    let t = "";
    for await (const c of r.stream) t += c;
    const s = JSON.parse(t)["subsonic-response"]?.song;
    if (!s) throw new Error("sin datos");
    return { segundos: Number(s.duration) || 0, genero: String(s.genre ?? ""), album: String(s.album ?? ""), caratula: String(s.coverArt ?? "") };
  });
}

/** Carátula y género de un disco escuchado en Spotify: primero el servidor de música y, si no está, Apple. */
interface Disco { caratula: string; genero: string }
const llano = (s: string) => s.toLowerCase().normalize("NFD").replace(/[^a-z0-9]/g, "");
async function disco(artista: string, album: string, hayMusica: boolean, apple: { quedan: number }, nuevas = { quedan: Infinity }, plazo = Infinity): Promise<Disco | undefined> {
  // Las carátulas del servidor de música cambian de dirección si se reorganiza: se vuelven a mirar a diario. Las de Apple, no.
  const vida = (d: Disco) => (d.caratula.startsWith("/api/musica/") ? DIA : 90 * DIA);
  return guardado(`sp-disco:${artista}|${album}`.slice(0, 300), vida, async () => {
    if (Date.now() > plazo || nuevas.quedan-- <= 0) throw new Error("Otro día");
    if (hayMusica) {
      try {
        const r = await musica.biblioteca("search3", { query: album, albumCount: "10", songCount: "0", artistCount: "0" }, undefined, true);
        let t = "";
        for await (const c of r.stream) t += c;
        const l = (JSON.parse(t)["subsonic-response"]?.searchResult3?.album ?? []) as any[];
        const a = l.find((x) => llano(String(x.name ?? "")) === llano(album) && llano(String(x.artist ?? "")) === llano(artista));
        if (a?.coverArt) return { caratula: `/api/musica/rest/getCoverArt?id=${encodeURIComponent(a.coverArt)}&size=400`, genero: String(a.genre ?? "") };
      } catch { /* el servidor de música no responde: se prueba con Apple */ }
    }
    if (apple.quedan-- <= 0) throw new Error("Otro día"); // Apple limita las consultas: el resto, la próxima vez
    const r = await fetch(`https://itunes.apple.com/search?${new URLSearchParams({ term: `${artista} ${album}`, entity: "album", country: "es", limit: "5" })}`, { signal: AbortSignal.timeout(8_000) });
    if (!r.ok) throw new Error(`Apple ${r.status}`);
    const l = ((await r.json()) as { results?: any[] }).results ?? [];
    const a = l.find((x) => llano(String(x.artistName ?? "")) === llano(artista)) ?? l[0];
    return { caratula: String(a?.artworkUrl100 ?? "").replace("100x100bb", "600x600bb"), genero: String(a?.primaryGenreName ?? "") };
  });
}

/** Apple solo admite unas 20 consultas por minuto: lo que falta se completa por detrás y sale la próxima vez que se abra. */
const pendientes = new Map<string, { artista: string; album: string }>();
let rellenando = false;
async function rellenar(hayMusica: boolean) {
  if (rellenando) return;
  rellenando = true;
  let fallos = 0;
  for (const [k, v] of pendientes) {
    pendientes.delete(k);
    const apple = { quedan: 1 };
    const d = await disco(v.artista, v.album, hayMusica, apple).catch(() => undefined);
    fallos = d ? 0 : fallos + 1;
    if (fallos >= 5) break; // Apple o la red no responden: otro día
    if (apple.quedan < 1) await new Promise((ok) => setTimeout(ok, 3_500).unref());
  }
  rellenando = false;
}

/** Todas las canciones de la biblioteca, por artista y título, para reconocer lo escuchado en Spotify. Se relee cada 6 h. */
let indice: { at: number; de: string; mapa: Map<string, Cancion[]> } | null = null;
async function biblioteca(): Promise<Map<string, Cancion[]>> {
  const cfg = musica.config();
  const de = `${cfg.urlLocal}|${cfg.urlExterna}|${cfg.usuario}`;
  if (indice && indice.de === de && Date.now() - indice.at < DIA / 4) return indice.mapa;
  const mapa = new Map<string, Cancion[]>();
  try {
    for (let desde = 0; desde < 100_000; desde += 500) {
      const r = await musica.biblioteca("search3", { query: "", artistCount: "0", albumCount: "0", songCount: "500", songOffset: String(desde) }, undefined, true);
      let t = "";
      for await (const c of r.stream) t += c;
      const l = (JSON.parse(t)["subsonic-response"]?.searchResult3?.song ?? []) as any[];
      for (const s of l) {
        const claves = [claveCancion(String(s.artist ?? ""), String(s.title ?? "")), claveEnDisco(String(s.album ?? ""), String(s.title ?? ""))];
        const c = { id: String(s.id ?? ""), segundos: Number(s.duration) || 0, genero: String(s.genre ?? ""), album: String(s.album ?? ""), caratula: String(s.coverArt ?? "") };
        for (const k of claves) { const v = mapa.get(k); if (v) v.push(c); else mapa.set(k, [c]); }
      }
      if (l.length < 500) break;
    }
  } catch { return indice?.de === de ? indice.mapa : mapa; }
  if (mapa.size) indice = { at: Date.now(), de, mapa };
  return mapa;
}
/** La de la biblioteca que es esa canción: la del mismo disco si está; si no, cualquiera con carátula. */
function enBiblioteca(mapa: Map<string, Cancion[]>, artista: string, titulo: string, album: string): Cancion | undefined {
  const l = mapa.get(claveCancion(artista, titulo)) ?? (album ? mapa.get(claveEnDisco(album, titulo)) : undefined);
  return l?.find((c) => c.caratula && llano(c.album) === llano(album)) ?? l?.find((c) => c.caratula);
}

/** La carátula que cada canción tiene ahora en el servidor de música. Manda sobre cualquiera guardada de antes. */
const actuales = (mios: Map<string, Cancion[]>) => new Map([...mios.values()].flat().map((c) => [c.id, c.caratula]));

/**
 * Navidrome puede cambiar el identificador de una canción (al reorganizar la biblioteca). Lo apuntado con el antiguo, y lo guardado
 * sobre él, ya no vale: se busca la misma canción por artista y título. `undefined` = el identificador sigue valiendo.
 */
function relevo(mios: Map<string, Cancion[]>): (m: { id: string; artista: string; titulo: string; album: string }) => Cancion | undefined {
  const vivas = new Set([...mios.values()].flatMap((l) => l.map((c) => c.id)));
  return (m) => (!vivas.size || m.id.startsWith("sp:") || m.id.startsWith("loc:") || vivas.has(m.id) ? undefined : enBiblioteca(mios, m.artista, m.titulo, m.album));
}

const sinTildes = (s: string) => s.toLowerCase().normalize("NFD").replace(/[^a-z0-9]/g, "");
/** Páginas de un libro: por su ISBN si lo tiene y, si no, por título y autor. 0 = no se sabe. */
const paginasDe = (titulo: string, autor: string, extId: string) => guardado(`paginas:${extId}|${titulo}|${autor}`.slice(0, 300), 180 * DIA, async () => {
  const isbn = extId.startsWith("isbn:") ? extId.slice(5) : "";
  if (isbn) {
    const n = (await libros.buscar(isbn)).resultados.find((l) => l.paginas > 0)?.paginas;
    if (n) return n;
  }
  const t = sinTildes(titulo);
  return (await libros.buscar(`${titulo} ${autor}`)).resultados.find((l) => l.paginas > 0 && sinTildes(l.titulo).startsWith(t))?.paginas ?? 0;
});

/** La categoría que declara el podcast en la cabecera de su feed (antes del primer episodio). */
export function categoriaDeFeed(xml: string): string {
  const i = xml.indexOf("<item");
  const m = (i < 0 ? xml : xml.slice(0, i)).match(/<itunes:category[^>]*?\stext\s*=\s*["']([^"']+)["']/i);
  return m ? m[1].replace(/&amp;/g, "&").trim() : "";
}
const categoria = (feed: string) => guardado(`categoria:${feed}`.slice(0, 500), 90 * DIA, async () => categoriaDeFeed(await fetchText(feed, 10_000)));

/** Carátula de cada canción escuchada (para el calendario): la del servidor de música o, en lo de Spotify, la de su disco. */
export async function caratulas(escuchas: { id: string; artista: string; album: string; titulo?: string }[]): Promise<Map<string, string>> {
  const cfg = musica.config();
  const hayMusica = !!cfg.usuario && !!(cfg.urlLocal || cfg.urlExterna) && musica.tienePassword();
  const unicas = [...new Map(escuchas.map((m) => [m.id, m])).values()]
    // Lo de Spotify se cruza sin red: va todo. Lo demás pregunta al servidor de música, con tope
    .filter((m, i) => m.id.startsWith("sp:") || i < 200);
  const salida = new Map<string, string>();
  const apple = { quedan: 6 };
  let fallos = 0;
  const mios = hayMusica && unicas.length ? await biblioteca() : new Map<string, Cancion[]>();
  const cambiada = relevo(mios), hoy = actuales(mios);
  await store.pool(unicas, 4, async (m) => {
    const mia = m.titulo ? (m.id.startsWith("sp:") ? enBiblioteca(mios, m.artista, m.titulo, m.album) : cambiada({ ...m, titulo: m.titulo })) : undefined;
    const suya = hoy.get(m.id);
    if (suya) { salida.set(m.id, `/api/musica/rest/getCoverArt?id=${encodeURIComponent(suya)}&size=300`); return; }
    if (mia) { salida.set(m.id, `/api/musica/rest/getCoverArt?id=${encodeURIComponent(mia.caratula)}&size=300`); return; }
    if (m.id.startsWith("sp:")) {
      const d = m.album ? await disco(m.artista, m.album, hayMusica, apple) : undefined;
      if (d?.caratula) salida.set(m.id, d.caratula);
    } else if (hayMusica && fallos < 8) {
      const c = await cancion(m.id);
      if (!c) fallos++;
      const arte = c?.caratula || (m.titulo ? enBiblioteca(mios, m.artista, m.titulo, m.album)?.caratula : "");
      if (arte) salida.set(m.id, `/api/musica/rest/getCoverArt?id=${encodeURIComponent(arte)}&size=300`);
    }
  });
  return salida;
}

export async function datos(desde: number, hasta: number) {
  const en = (t: number) => t >= desde && t < hasta;
  const podcasts = db.prepare("SELECT id, feed_url AS feed, title AS titulo, image_url AS imagen FROM podcasts").all() as { feed: string; titulo: string; imagen: string | null; categoria?: string }[];
  const terminados = db.prepare(`SELECT e.id AS epId, p.feed_url AS feed, e.title AS titulo, c.at, e.pub_date AS publicado, e.image_url AS imagen
      FROM completions c JOIN episodes e ON e.id = c.episode_id JOIN podcasts p ON p.id = e.podcast_id`).all();
  const escucha = db.prepare(`SELECT p.feed_url AS feed, t.day AS dia, t.ms FROM listen_time t JOIN episodes e ON e.id = t.episode_id JOIN podcasts p ON p.id = e.podcast_id`).all() as { feed: string; dia: string; ms: number }[];
  // De qué va cada podcast escuchado en el periodo
  const dias = (t: number) => new Date(t).toLocaleDateString("sv-SE");
  const oidos = new Set(escucha.filter((e) => e.dia >= dias(desde) && e.dia <= dias(hasta)).map((e) => e.feed));
  await store.pool(podcasts.filter((p) => oidos.has(p.feed)).slice(0, 40), 4, async (p) => { p.categoria = (await categoria(p.feed)) || undefined; });

  // Series, películas y libros
  const filas = [...diario.lista("tv"), ...diario.lista("movie"), ...diario.lista("book")];
  const conActividad = filas.filter((x) => x.tipo !== "book" && x.tmdb_id > 0 && diario.tieneClave()
    && (en(x.visto_en) || x.revistas.some(en) || Object.values(x.eps_fechas).some(en))).slice(0, 200);
  const extra = new Map<number, Record<string, unknown>>();
  await store.pool(conActividad, 4, async (x) => {
    const tipo = x.tipo as "tv" | "movie";
    const e: Record<string, any> = { ...(await guardado(`ficha:${tipo}:${x.tmdb_id}`, 30 * DIA, async () =>
      extraDeTmdb(await diario.tmdb(`/${tipo}/${x.tmdb_id}`, { append_to_response: tipo === "tv" ? "aggregate_credits" : "credits" }), tipo)) ?? {}) };
    if (tipo === "tv") {
      const emision: Record<string, string> = {};
      const min: number[] = [];
      const temps = new Set(Object.entries(x.eps_fechas).filter(([, at]) => en(at)).map(([k]) => Number(k.split("x")[0])));
      for (const n of temps) for (const c of (await temporada(x.tmdb_id, n)) ?? []) { emision[`${n}x${c.n}`] = c.fecha; if (c.min) min.push(c.min); }
      e.emision = emision;
      if (min.length) e.duracion = Math.round(min.reduce((a, b) => a + b, 0) / min.length);
    }
    extra.set(x.id, e);
  });
  const leidos = filas.filter((x) => x.tipo === "book" && x.estado === "visto" && (en(x.visto_en) || x.revistas.some(en))).slice(0, 30);
  await store.pool(leidos, 2, async (x) => {
    const n = await paginasDe(x.titulo, x.autor, x.ext_id);
    if (n) extra.set(x.id, { paginas: n });
  });
  const fichas = filas.map((x) => ({
    id: x.id, tipo: x.tipo, titulo: x.titulo, anio: x.anio, poster: x.poster, estado: x.estado, nota: x.nota, vistoEn: x.visto_en, epsFechas: x.eps_fechas,
    revistas: x.revistas, autor: x.autor, estreno: x.estreno, updatedAt: x.updated_at, ...(extra.get(x.id) ?? {}),
  }));

  // Música. Puede haber más de cien mil escuchas (historial de Spotify): enteras solo van las del periodo y las del año
  // anterior; de lo más antiguo basta un resumen por artista.
  const todas = db.prepare("SELECT CASE WHEN song_id LIKE 'nd:%' THEN substr(song_id, 4) ELSE song_id END AS id, title, artist, album, at, ms FROM music_listens ORDER BY at").all() as { id: string; title: string; artist: string; album: string; at: number; ms: number }[];
  const escuchas = todas.filter((m) => m.at >= desde - 370 * DIA && m.at < hasta);
  const cfg = musica.config();
  const hayMusica = !!cfg.usuario && !!(cfg.urlLocal || cfg.urlExterna) && musica.tienePassword();
  const plazo = Date.now() + 15_000; // lo que no llegue a tiempo del servidor de música, otro día
  const mios = hayMusica && escuchas.length ? await biblioteca() : new Map<string, Cancion[]>();
  const halladas = new Map<string, Cancion | undefined>();
  const mia = (m: { artist: string; title: string; album: string }) => {
    const k = `${m.artist}\n${m.title}\n${m.album}`;
    if (!halladas.has(k)) halladas.set(k, enBiblioteca(mios, m.artist, m.title, m.album));
    return halladas.get(k);
  };
  const cambiada = relevo(mios), hoy = actuales(mios);
  const nueva = (m: (typeof escuchas)[number]) => cambiada({ id: m.id, artista: m.artist, titulo: m.title, album: m.album });
  const ids = [...new Set(escuchas.filter((m) => en(m.at) && !m.id.startsWith("sp:") && !nueva(m)).map((m) => m.id).reverse())];
  const canciones = new Map<string, Cancion>();
  if (hayMusica) {
    let fallos = 0;
    await store.pool(ids, 4, async (id) => {
      if ((fallos >= 8 && canciones.size === 0) || Date.now() > plazo) return; // el servidor de música no responde: no insistir
      const c = await cancion(id);
      if (c) canciones.set(id, c); else fallos++;
    });
  }
  // Con su id o, si ya no vale (o es de Spotify o del móvil), la misma canción de la biblioteca
  const suArte = (m: (typeof escuchas)[number]) => hoy.get(m.id) || nueva(m)?.caratula || canciones.get(m.id)?.caratula || mia(m)?.caratula || "";
  const portada = (arte: string) => `/api/musica/rest/getCoverArt?id=${encodeURIComponent(arte)}&size=400`;
  const veces = new Map<string, { artista: string; album: string; n: number }>();
  for (const m of escuchas) if (m.album && en(m.at) && !suArte(m)) {
    const k = `${m.artist}|${m.album}`, v = veces.get(k);
    if (v) v.n++; else veces.set(k, { artista: m.artist, album: m.album, n: 1 });
  }
  const discos = new Map<string, Disco>();
  const apple = { quedan: 18 };
  // Lo ya buscado sale de lo guardado; consultas nuevas, unas pocas cada vez para no hacer esperar
  const nuevas = { quedan: 80 };
  await store.pool([...veces].sort((a, b) => b[1].n - a[1].n), 3, async ([k, v]) => {
    const d = await disco(v.artista, v.album, hayMusica, apple, nuevas, plazo);
    if (d) discos.set(k, d);
  });
  for (const [k, v] of veces) if (!discos.has(k)) pendientes.set(k, v);
  void rellenar(hayMusica);
  const musicaLista = escuchas.map((m) => {
    const relevada = nueva(m);
    const c = relevada ?? canciones.get(m.id) ?? mia(m);
    const d = discos.get(`${m.artist}|${m.album}`);
    const arte = suArte(m);
    return {
      id: relevada?.id || m.id, titulo: m.title, artista: m.artist, album: m.album || c?.album || "", genero: c?.genero || d?.genero || "", at: m.at, segundos: m.ms ? Math.round(m.ms / 1000) : c?.segundos ?? 0,
      caratula: arte ? portada(arte) : d?.caratula || null,
    };
  });
  const porArtista = new Map<string, { artista: string; n: number; primero: number; ultimo: number; caratula: string | null }>();
  for (const m of todas) {
    const a = porArtista.get(m.artist);
    if (a) { a.n++; a.ultimo = m.at; continue; }
    const c = mia(m)?.caratula;
    porArtista.set(m.artist, { artista: m.artist, n: 1, primero: m.at, ultimo: m.at, caratula: c ? portada(c) : null });
  }
  return { podcasts, terminados, escucha, musica: musicaLista, artistas: [...porArtista.values()], fichas, notas: notas.textos() };
}
