// Diario de series y películas, con TMDB para buscar (títulos y sinopsis en español, carátulas).
// La clave de TMDB se guarda cifrada como la contraseña de música y nunca sale del servidor.
import { db } from "./db.js";
import { cifrar, descifrar } from "./musica.js";

export type Tipo = "tv" | "movie";
export type Estado = "pendiente" | "viendo" | "visto";
export interface Item {
  id: number; tipo: Tipo; tmdb_id: number; titulo: string; anio: number; poster: string | null; sinopsis: string;
  estado: Estado; nota: number; comentario: string; visto_en: number; eps: string[]; total_eps: number; created_at: number; updated_at: number;
}
export interface Resultado { tmdbId: number; tipo: Tipo; titulo: string; anio: number; poster: string | null; sinopsis: string }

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

async function tmdb(ruta: string, params: Record<string, string> = {}): Promise<any> {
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
    ? ((j.seasons ?? []) as any[]).filter((s) => s.season_number > 0 && s.episode_count > 0).map((s) => ({ n: Number(s.season_number), capitulos: Number(s.episode_count), nombre: String(s.name ?? "") }))
    : [];
  return { ...base, temporadas, totalEps: temporadas.reduce((a, t) => a + t.capitulos, 0) };
}

export async function temporada(id: number, n: number) {
  const j = await tmdb(`/tv/${id}/season/${n}`);
  return ((j.episodes ?? []) as any[]).map((e) => ({ n: Number(e.episode_number), titulo: String(e.name ?? ""), fecha: String(e.air_date ?? "") }));
}

// ---------- Diario ----------
const fila = (r: any): Item => ({ ...r, eps: (() => { try { return JSON.parse(r.eps); } catch { return []; } })() });

export const lista = (tipo?: string): Item[] =>
  (tipo === "tv" || tipo === "movie"
    ? db.prepare("SELECT * FROM media_items WHERE tipo = ? ORDER BY updated_at DESC").all(tipo)
    : db.prepare("SELECT * FROM media_items ORDER BY updated_at DESC").all()).map(fila);
export const uno = (id: number): Item | undefined => { const r = db.prepare("SELECT * FROM media_items WHERE id = ?").get(id); return r ? fila(r) : undefined; };

const TIPOS = new Set(["tv", "movie"]);
const ESTADOS = new Set(["pendiente", "viendo", "visto"]);

export function notaValida(n: unknown): number {
  if (!Number.isInteger(n) || (n as number) < 0 || (n as number) > 10) throw new Error("La nota va de 1 a 10 estrellas, sin medias");
  return n as number;
}

export function crear(b: Record<string, unknown>): Item {
  const tipo = String(b.tipo ?? "");
  if (!TIPOS.has(tipo)) throw new Error("El tipo debe ser tv o movie");
  const titulo = String(b.titulo ?? "").trim();
  if (!titulo) throw new Error("Falta el título");
  const tmdbId = Number.isInteger(b.tmdb_id) ? (b.tmdb_id as number) : 0;
  if (tmdbId > 0) {
    const ya = db.prepare("SELECT id FROM media_items WHERE tipo = ? AND tmdb_id = ?").get(tipo, tmdbId) as { id: number } | undefined;
    if (ya) return uno(ya.id)!;
  }
  const estado = ESTADOS.has(String(b.estado)) ? String(b.estado) : "pendiente";
  const ahora = Date.now();
  const r = db.prepare(`INSERT INTO media_items (tipo, tmdb_id, titulo, anio, poster, sinopsis, estado, nota, comentario, visto_en, eps, total_eps, created_at, updated_at)
    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)`).run(
    tipo, tmdbId, titulo, Number.isInteger(b.anio) ? b.anio as number : 0, typeof b.poster === "string" && b.poster ? b.poster : null, String(b.sinopsis ?? ""),
    estado, b.nota === undefined ? 0 : notaValida(b.nota), String(b.comentario ?? ""), Number.isFinite(b.visto_en) ? Number(b.visto_en) : (estado === "visto" ? ahora : 0),
    JSON.stringify(Array.isArray(b.eps) ? b.eps.map(String) : []), Number.isInteger(b.total_eps) ? b.total_eps as number : 0, ahora, ahora);
  return uno(Number(r.lastInsertRowid))!;
}

/** Cambia lo que venga en `b`: estado, nota, comentario, fecha, capítulos vistos, título, año, sinopsis. */
export function cambiar(id: number, b: Record<string, unknown>): Item {
  const it = uno(id);
  if (!it) throw new Error("No existe");
  const n = { ...it } as Item;
  if (b.estado !== undefined) { if (!ESTADOS.has(String(b.estado))) throw new Error("Estado no válido"); n.estado = b.estado as Estado; if (n.estado === "visto" && !n.visto_en) n.visto_en = Date.now(); }
  if (b.nota !== undefined) n.nota = notaValida(b.nota);
  if (b.comentario !== undefined) n.comentario = String(b.comentario);
  if (b.visto_en !== undefined) n.visto_en = Number(b.visto_en) || 0;
  if (Array.isArray(b.eps)) n.eps = b.eps.map(String);
  if (b.titulo !== undefined && String(b.titulo).trim()) n.titulo = String(b.titulo).trim();
  if (b.anio !== undefined && Number.isInteger(b.anio)) n.anio = b.anio as number;
  if (b.sinopsis !== undefined) n.sinopsis = String(b.sinopsis);
  if (b.total_eps !== undefined && Number.isInteger(b.total_eps)) n.total_eps = b.total_eps as number;
  // Una serie con todos los capítulos vistos está vista; con alguno, «viendo»
  if (n.tipo === "tv" && Array.isArray(b.eps)) {
    if (n.total_eps > 0 && n.eps.length >= n.total_eps) { n.estado = "visto"; if (!n.visto_en) n.visto_en = Date.now(); }
    else if (n.eps.length > 0 && n.estado === "pendiente") n.estado = "viendo";
  }
  db.prepare("UPDATE media_items SET titulo=?, anio=?, sinopsis=?, estado=?, nota=?, comentario=?, visto_en=?, eps=?, total_eps=?, updated_at=? WHERE id=?")
    .run(n.titulo, n.anio, n.sinopsis, n.estado, n.nota, n.comentario, n.visto_en, JSON.stringify(n.eps), n.total_eps, Date.now(), id);
  return uno(id)!;
}

export const borrar = (id: number) => { db.prepare("DELETE FROM media_items WHERE id = ?").run(id); };
