// Diario de series y películas, con TMDB para buscar (títulos y sinopsis en español, carátulas).
// La clave de TMDB se guarda cifrada como la contraseña de música y nunca sale del servidor.
import { db } from "./db.js";
import { cifrar, descifrar } from "./musica.js";

export type Tipo = "tv" | "movie";
export type TipoDiario = Tipo | "book";
export type Estado = "pendiente" | "viendo" | "visto" | "dejada";
export interface Item {
  id: number; tipo: TipoDiario; tmdb_id: number; titulo: string; anio: number; poster: string | null; sinopsis: string;
  estado: Estado; nota: number; comentario: string; visto_en: number; eps: string[]; total_eps: number; created_at: number; updated_at: number;
  liked: boolean; estreno: string; eps_fechas: Record<string, number>; revistas: number[];
  /** 0.22 (libros): autor e id externo (ISBN, id de Google Books o de Calibre). */
  autor: string; ext_id: string;
}
export interface Resultado { tmdbId: number; tipo: Tipo; titulo: string; anio: number; poster: string | null; sinopsis: string; estreno: string }

const leer = (k: string) => (db.prepare("SELECT value FROM settings WHERE key = ?").get(k) as { value: string } | undefined)?.value;
const escribir = (k: string, v: string) => db.prepare("INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value").run(k, v);

export const clave = (): string => { const c = leer("tmdb_clave"); return c ? descifrar(c) ?? "" : ""; };
export const tieneClave = () => clave() !== "";
export function guardarClave(c: string) {
  const limpia = c.trim();
  if (limpia === "") db.prepare("DELETE FROM settings WHERE key = 'tmdb_clave'").run();
  else escribir("tmdb_clave", cifrar(limpia));
}

// ---------- TMDB ----------
const BASE = "https://api.themoviedb.org/3";
export const urlPoster = (p?: string | null) => (p ? `https://image.tmdb.org/t/p/w342${p}` : null);

/** TMDB da dos tipos de clave: la «clave de API» (32 caracteres, va en la dirección) y el «token de acceso» (largo, va en una cabecera). */
export function peticion(ruta: string, params: Record<string, string>, k: string): { url: string; headers: Record<string, string> } {
  const u = new URL(BASE + ruta);
  u.searchParams.set("language", "es-ES");
  for (const [a, b] of Object.entries(params)) u.searchParams.set(a, b);
  const headers: Record<string, string> = { Accept: "application/json" };
  if (k.length > 40) headers.Authorization = `Bearer ${k}`; else u.searchParams.set("api_key", k);
  return { url: u.toString(), headers };
}

export async function tmdb(ruta: string, params: Record<string, string> = {}): Promise<any> {
  const k = clave();
  if (!k) throw new Error("Falta la clave de TMDB (Ajustes → General)");
  const { url, headers } = peticion(ruta, params, k);
  const r = await fetch(url, { headers, signal: AbortSignal.timeout(15_000) });
  if (r.status === 401) throw new Error("TMDB no acepta la clave. Revísala en Ajustes → General");
  if (!r.ok) throw new Error(`TMDB respondió ${r.status}`);
  return r.json();
}

const anioDe = (f?: string) => { const n = parseInt((f ?? "").slice(0, 4), 10); return Number.isFinite(n) ? n : 0; };

export function resultados(json: any, tipo: Tipo): Resultado[] {
  return ((json?.results ?? []) as any[]).slice(0, 20).map((r) => ({
    tmdbId: Number(r.id), tipo, titulo: String((tipo === "tv" ? r.name : r.title) ?? ""), anio: anioDe(tipo === "tv" ? r.first_air_date : r.release_date),
    poster: urlPoster(r.poster_path), sinopsis: String(r.overview ?? ""),
    estreno: String((tipo === "tv" ? r.first_air_date : r.release_date) ?? ""),
  })).filter((r) => r.tmdbId > 0 && r.titulo);
}

export async function buscar(q: string, tipo: Tipo): Promise<Resultado[]> {
  if (!q.trim()) return [];
  return resultados(await tmdb(`/search/${tipo}`, { query: q.trim(), include_adult: "false" }), tipo);
}

/** Ficha completa: para una serie, sus temporadas con el número de capítulos. */
export async function detalle(tipo: Tipo, id: number) {
  const j = await tmdb(`/${tipo}/${id}`);
  const base = resultados({ results: [j] }, tipo)[0];
  const temporadas = tipo === "tv"
    ? ((j.seasons ?? []) as any[]).filter((s) => s.season_number > 0 && s.episode_count > 0).map((s) => ({ n: Number(s.season_number), capitulos: Number(s.episode_count), nombre: String(s.name ?? ""), poster: s.poster_path ? `https://image.tmdb.org/t/p/w185${s.poster_path}` : null }))
    : [];
  return { ...base, temporadas, totalEps: temporadas.reduce((a, t) => a + t.capitulos, 0) };
}

export async function temporada(id: number, n: number) {
  const j = await tmdb(`/tv/${id}/season/${n}`);
  return ((j.episodes ?? []) as any[]).map((e) => ({ n: Number(e.episode_number), titulo: String(e.name ?? ""), fecha: String(e.air_date ?? "") }));
}

/** Ficha de una temporada: nombre, sinopsis, estreno y carátula. */
export async function infoTemporada(id: number, n: number) {
  const j = await tmdb(`/tv/${id}/season/${n}`);
  return { nombre: String(j.name ?? ""), sinopsis: String(j.overview ?? ""), fecha: String(j.air_date ?? ""), poster: j.poster_path ? `https://image.tmdb.org/t/p/w342${j.poster_path}` : null, capitulos: ((j.episodes ?? []) as any[]).length };
}

/** Temporadas y próxima emisión de una serie, para la vista de lista. Se guarda en memoria 12 horas (no se toca la base de datos). */
export interface InfoSerie { temporadas: number; proxima: string; proximaT: number; proximaE: number; enEmision: boolean; capsPorTemporada: Record<string, number>; prevista: boolean; posters: Record<string, string>; fuenteTrakt?: boolean }
/** Fuente de fechas de reserva (Trakt, 0.22): solo se pide cuando TMDB no da fecha ni de capítulo ni de temporada. */
export let fechaDeReserva: ((tmdbId: number) => Promise<{ fecha: string; t: number; e: number } | null>) | null = null;
export const registrarFechaDeReserva = (f: typeof fechaDeReserva) => { fechaDeReserva = f; };
const cacheInfo = new Map<number, { t: number; v: InfoSerie }>();
/** Olvida la información guardada de una serie (al añadirla) para que se lea de TMDB al momento. */
export function olvidarInfo(id: number) { cacheInfo.delete(id); }
export async function infoSeries(ids: number[]): Promise<Record<number, InfoSerie>> {
  const out: Record<number, InfoSerie> = {};
  const faltan: number[] = [];
  for (const id of ids) { const c = cacheInfo.get(id); if (c && Date.now() - c.t < 12 * 3600_000) out[id] = c.v; else faltan.push(id); }
  let i = 0;
  const obrero = async () => {
    while (i < faltan.length) {
      const id = faltan[i++];
      try {
        const j = await tmdb(`/tv/${id}`);
        const n = j.next_episode_to_air;
        let proxima = String(n?.air_date ?? ""); let prevista = false;
        // El capítulo puede venir sin día aunque su temporada ya tenga estreno previsto (caso «Silo» T4)
        if (!proxima && Number(n?.season_number ?? 0) > 0) {
          try { const t = await tmdb(`/tv/${id}/season/${n.season_number}`); if (t?.air_date) { proxima = String(t.air_date); prevista = true; } } catch { /* sin fecha de temporada */ }
        }
        // Serie nueva sin «próximo capítulo» en TMDB: estreno de su primera temporada futura o el de la serie
        let tFecha = 0;
        if (!proxima) {
          const hoyS = new Date().toISOString().slice(0, 10);
          const fut = ((j.seasons ?? []) as any[]).filter((x) => x.season_number > 0 && x.air_date && String(x.air_date) >= hoyS).sort((x, y) => String(x.air_date).localeCompare(String(y.air_date)))[0];
          if (fut) { proxima = String(fut.air_date); prevista = true; if (!n) tFecha = Number(fut.season_number); }
          else if (j.first_air_date && String(j.first_air_date) >= hoyS) { proxima = String(j.first_air_date); if (!n) tFecha = 1; }
        }
        let detalleTrakt: { t: number; e: number } | null = null;
        if (!proxima && fechaDeReserva) {
          try { const x = await fechaDeReserva(id); if (x) { proxima = x.fecha; prevista = true; detalleTrakt = { t: x.t, e: x.e }; } } catch { /* sin Trakt */ }
        }
        const v: InfoSerie = {
          temporadas: ((j.seasons ?? []) as any[]).filter((s) => s.season_number > 0 && (s.episode_count > 0 || s.air_date)).length,
          proxima, prevista, proximaT: Number(n?.season_number ?? detalleTrakt?.t ?? tFecha), proximaE: Number(n?.episode_number ?? detalleTrakt?.e ?? (tFecha ? 1 : 0)), fuenteTrakt: detalleTrakt !== null,
          posters: Object.fromEntries(((j.seasons ?? []) as any[]).filter((s) => s.season_number > 0 && s.poster_path).map((s) => [String(s.season_number), `https://image.tmdb.org/t/p/w342${s.poster_path}`])),
          enEmision: j.in_production === true && j.status !== "Ended" && j.status !== "Canceled",
          capsPorTemporada: Object.fromEntries(((j.seasons ?? []) as any[]).filter((s) => s.season_number > 0).map((s) => [String(s.season_number), Number(s.episode_count ?? 0)])),
        };
        cacheInfo.set(id, { t: Date.now(), v }); out[id] = v;
      } catch { /* sin datos de esa serie */ }
    }
  };
  await Promise.all([obrero(), obrero(), obrero(), obrero(), obrero(), obrero()]);
  return out;
}

/** Dónde ver una serie o película en España (TMDB, datos de JustWatch). Caché en memoria 12 horas. */
export interface Plataforma { nombre: string; logo: string | null }
export interface DondeVer { link: string; suscripcion: Plataforma[]; alquiler: Plataforma[]; compra: Plataforma[] }
const cacheDonde = new Map<string, { t: number; v: DondeVer }>();
export async function dondeVer(tipo: Tipo, id: number): Promise<DondeVer> {
  const k = `${tipo}:${id}`; const c = cacheDonde.get(k);
  if (c && Date.now() - c.t < 12 * 3600_000) return c.v;
  const j = await tmdb(`/${tipo}/${id}/watch/providers`);
  const es = j?.results?.ES ?? {};
  const mapa = (a: any[] | undefined): Plataforma[] => (a ?? []).map((p) => ({ nombre: String(p.provider_name ?? ""), logo: p.logo_path ? `https://image.tmdb.org/t/p/w92${p.logo_path}` : null })).filter((p) => p.nombre);
  const v: DondeVer = { link: String(es.link ?? ""), suscripcion: mapa(es.flatrate), alquiler: mapa(es.rent), compra: mapa(es.buy) };
  cacheDonde.set(k, { t: Date.now(), v }); return v;
}

/** Ficha de un capítulo (para la ventana emergente). */
export async function capitulo(id: number, t: number, e: number) {
  const j = await tmdb(`/tv/${id}/season/${t}/episode/${e}`);
  return {
    t, e, titulo: String(j.name ?? ""), sinopsis: String(j.overview ?? ""), fecha: String(j.air_date ?? ""), duracion: Number(j.runtime ?? 0),
    imagen: j.still_path ? `https://image.tmdb.org/t/p/w300${j.still_path}` : null, nota: Math.round(Number(j.vote_average ?? 0) * 10) / 10,
  };
}

/** Próximos estrenos: siguiente capítulo de las series empezadas (viendo o vistas, no dejadas) y fecha de las pendientes. */
export interface Estreno { id: number; tipo: Tipo; titulo: string; poster: string | null; fecha: string; detalle: string; origen: "serie" | "pendiente" }
const cacheEstreno = new Map<string, { t: number; v: { fecha: string; detalle: string } }>();
export async function estrenos(): Promise<Estreno[]> {
  const hoy = new Date().toISOString().slice(0, 10);
  const todos = lista().filter((i) => i.tmdb_id > 0 && i.estado !== "dejada");
  const series = todos.filter((i) => i.tipo === "tv" && (i.estado === "viendo" || i.estado === "visto" || i.estado === "pendiente"));
  const pend = todos.filter((i) => i.estado === "pendiente" && i.tipo !== "tv");
  const out: Estreno[] = [];
  const info = await infoSeries(series.map((i) => i.tmdb_id)).catch(() => ({} as Record<number, InfoSerie>));
  for (const i of series) {
    const f = info[i.tmdb_id];
    const det = (f?.proximaT ? `T${f.proximaT}·E${f.proximaE}` : "Próximo capítulo") + (f?.prevista ? (f.fuenteTrakt ? " · prevista (Trakt)" : " · prevista") : "");
    if (f?.proxima && f.proxima >= hoy) out.push({ id: i.id, tipo: "tv", titulo: i.titulo, poster: i.poster, fecha: f.proxima, detalle: det, origen: "serie" });
    else if (f && !f.proxima && f.proximaT > 0) out.push({ id: i.id, tipo: "tv", titulo: i.titulo, poster: i.poster, fecha: "", detalle: det, origen: "serie" }); // sin fecha todavía
  }
  let n = 0;
  const obrero = async () => {
    while (n < pend.length) {
      const i = pend[n++]; const k = `${i.tipo}:${i.tmdb_id}`; let v = cacheEstreno.get(k);
      if (!v || Date.now() - v.t > 12 * 3600_000) {
        try {
          const j = await tmdb(`/${i.tipo}/${i.tmdb_id}`);
          const fecha = i.tipo === "tv" ? String(j.next_episode_to_air?.air_date ?? j.first_air_date ?? "") : String(j.release_date ?? "");
          v = { t: Date.now(), v: { fecha, detalle: i.tipo === "tv" ? (j.next_episode_to_air ? `T${j.next_episode_to_air.season_number}·E${j.next_episode_to_air.episode_number}` : "Estreno") : "Estreno" } };
          cacheEstreno.set(k, v);
        } catch { continue; }
      }
      if (v.v.fecha && v.v.fecha >= hoy) out.push({ id: i.id, tipo: i.tipo as Tipo, titulo: i.titulo, poster: i.poster, fecha: v.v.fecha, detalle: v.v.detalle, origen: "pendiente" });
    }
  };
  await Promise.all([obrero(), obrero(), obrero(), obrero(), obrero(), obrero()]);
  return out.sort((a, b) => (a.fecha || "9").localeCompare(b.fecha || "9"));
}

// ---------- Diario ----------
const json = <T,>(s: string, vacio: T): T => { try { return JSON.parse(s) ?? vacio; } catch { return vacio; } };
const fila = (r: any): Item => ({ ...r, eps: json<string[]>(r.eps, []), eps_fechas: json<Record<string, number>>(r.eps_fechas, {}), revistas: json<number[]>(r.revistas, []), liked: !!r.liked });
const revistasLimpias = (v: unknown): number[] => (Array.isArray(v) ? [...new Set(v.map(Number).filter((x) => Number.isFinite(x) && x > 0))].sort((a, b) => a - b) : []);
const fechasLimpias = (v: unknown, eps: string[]): Record<string, number> => {
  const o: Record<string, number> = {};
  if (v && typeof v === "object") for (const [k, x] of Object.entries(v as Record<string, unknown>)) if (eps.includes(k) && Number.isFinite(x) && Number(x) > 0) o[k] = Number(x);
  return o;
};
const maxFecha = (f: Record<string, number>) => Math.max(0, ...Object.values(f));

export const lista = (tipo?: string): Item[] =>
  (tipo === "tv" || tipo === "movie" || tipo === "book"
    ? db.prepare("SELECT * FROM media_items WHERE tipo = ? ORDER BY updated_at DESC").all(tipo)
    : db.prepare("SELECT * FROM media_items ORDER BY updated_at DESC").all()).map(fila);
export const uno = (id: number): Item | undefined => { const r = db.prepare("SELECT * FROM media_items WHERE id = ?").get(id); return r ? fila(r) : undefined; };

const TIPOS = new Set(["tv", "movie", "book"]);
const ESTADOS = new Set(["pendiente", "viendo", "visto", "dejada"]);

export function notaValida(n: unknown): number {
  if (!Number.isInteger(n) || (n as number) < 0 || (n as number) > 10) throw new Error("La nota va de 1 a 10 estrellas, sin medias");
  return n as number;
}

export function crear(b: Record<string, unknown>): Item {
  const tipo = String(b.tipo ?? "");
  if (!TIPOS.has(tipo)) throw new Error("El tipo debe ser tv, movie o book");
  const titulo = String(b.titulo ?? "").trim();
  if (!titulo) throw new Error("Falta el título");
  const tmdbId = Number.isInteger(b.tmdb_id) ? (b.tmdb_id as number) : 0;
  if (tmdbId > 0) olvidarInfo(tmdbId);
  if (tmdbId > 0) {
    const ya = db.prepare("SELECT id FROM media_items WHERE tipo = ? AND tmdb_id = ?").get(tipo, tmdbId) as { id: number } | undefined;
    if (ya) return uno(ya.id)!;
  }
  const autor = String(b.autor ?? "").trim(); const extId = String(b.ext_id ?? "").trim();
  if (tipo === "book") { // sin duplicados: por id externo o por título + autor
    const ya = (extId
      ? db.prepare("SELECT id FROM media_items WHERE tipo = 'book' AND ext_id = ?").get(extId)
      : undefined) ?? db.prepare("SELECT id FROM media_items WHERE tipo = 'book' AND lower(titulo) = lower(?) AND lower(autor) = lower(?)").get(titulo, autor);
    if (ya) return uno((ya as { id: number }).id)!;
  }
  const estado = ESTADOS.has(String(b.estado)) ? String(b.estado) : "pendiente";
  const ahora = Date.now();
  // Un libro leído puede no tener fecha (importado de Calibre): se guarda 0 y no «hoy»
  const sinFecha = tipo === "book" && b.visto_en === 0;
  const r = db.prepare(`INSERT INTO media_items (tipo, tmdb_id, titulo, anio, poster, sinopsis, estado, nota, comentario, visto_en, eps, total_eps, created_at, updated_at, liked, estreno, eps_fechas, revistas, autor, ext_id)
    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)`).run(
    tipo, tmdbId, titulo, Number.isInteger(b.anio) ? b.anio as number : 0, typeof b.poster === "string" && b.poster ? b.poster : null, String(b.sinopsis ?? ""),
    estado, b.nota === undefined ? 0 : notaValida(b.nota), String(b.comentario ?? ""), Number.isFinite(b.visto_en) ? Number(b.visto_en) : (estado === "visto" && !sinFecha ? ahora : 0),
    JSON.stringify(Array.isArray(b.eps) ? b.eps.map(String) : []), Number.isInteger(b.total_eps) ? b.total_eps as number : 0, ahora, ahora,
    b.liked ? 1 : 0, String(b.estreno ?? ""), JSON.stringify(fechasLimpias(b.eps_fechas, Array.isArray(b.eps) ? b.eps.map(String) : [])), JSON.stringify(revistasLimpias(b.revistas)), autor, extId);
  return uno(Number(r.lastInsertRowid))!;
}

/** Cambia lo que venga en `b`: estado, nota, comentario, fecha de visionado, capítulos vistos (con su fecha), corazón, título, año, sinopsis. */
export function cambiar(id: number, b: Record<string, unknown>): Item {
  const it = uno(id);
  if (!it) throw new Error("No existe");
  const n = { ...it } as Item;
  if (b.estado !== undefined) {
    if (!ESTADOS.has(String(b.estado))) throw new Error("Estado no válido");
    n.estado = b.estado as Estado;
    if (n.estado === "visto" && !n.visto_en && !(n.tipo === "book" && b.visto_en === 0)) n.visto_en = Date.now();
    // «Dejada»: guarda la fecha de lo último que viste (el último capítulo con fecha); sin capítulos, ninguna
    if (n.estado === "dejada") n.visto_en = maxFecha(n.eps_fechas) || 0;
    else if (n.estado !== "visto") n.visto_en = 0;
  }
  if (b.nota !== undefined) n.nota = notaValida(b.nota);
  if (b.comentario !== undefined) n.comentario = String(b.comentario);
  if (b.visto_en !== undefined) n.visto_en = Number(b.visto_en) || 0;
  if (b.liked !== undefined) n.liked = !!b.liked;
  if (b.estreno !== undefined) n.estreno = String(b.estreno);
  if (b.revistas !== undefined) n.revistas = revistasLimpias(b.revistas);
  if (Array.isArray(b.eps)) n.eps = b.eps.map(String);
  if (b.eps_fechas !== undefined || Array.isArray(b.eps)) n.eps_fechas = fechasLimpias(b.eps_fechas ?? n.eps_fechas, n.eps);
  if (b.titulo !== undefined && String(b.titulo).trim()) n.titulo = String(b.titulo).trim();
  if (b.anio !== undefined && Number.isInteger(b.anio)) n.anio = b.anio as number;
  if (b.sinopsis !== undefined) n.sinopsis = String(b.sinopsis);
  if (b.autor !== undefined) n.autor = String(b.autor).trim();
  if (b.total_eps !== undefined && Number.isInteger(b.total_eps)) n.total_eps = b.total_eps as number;
  // Una serie con todos los capítulos vistos está vista (con la fecha del último); con alguno, «viendo»; si quitas alguno, deja de estar vista
  if (n.tipo === "tv" && Array.isArray(b.eps)) {
    if (n.total_eps > 0 && n.eps.length >= n.total_eps) { n.estado = "visto"; n.visto_en = maxFecha(n.eps_fechas) || n.visto_en || Date.now(); }
    else if (n.estado === "dejada") n.visto_en = maxFecha(n.eps_fechas) || n.visto_en; // una serie dejada sigue dejada aunque marques o quites capítulos
    else if (n.eps.length > 0 && (n.estado === "pendiente" || n.estado === "visto") && n.total_eps > 0) { n.estado = "viendo"; n.visto_en = 0; }
    else if (n.eps.length > 0 && n.estado === "pendiente") n.estado = "viendo";
  }
  db.prepare("UPDATE media_items SET titulo=?, anio=?, sinopsis=?, estado=?, nota=?, comentario=?, visto_en=?, eps=?, total_eps=?, updated_at=?, liked=?, estreno=?, eps_fechas=?, revistas=?, autor=? WHERE id=?")
    .run(n.titulo, n.anio, n.sinopsis, n.estado, n.nota, n.comentario, n.visto_en, JSON.stringify(n.eps), n.total_eps, Date.now(), n.liked ? 1 : 0, n.estreno, JSON.stringify(n.eps_fechas), JSON.stringify(n.revistas), n.autor, id);
  return uno(id)!;
}

export const borrar = (id: number) => { db.prepare("DELETE FROM media_items WHERE id = ?").run(id); };
