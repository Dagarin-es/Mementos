// Libros (0.22): búsqueda en castellano (Google Books, con Open Library de apoyo) e importación desde Calibre-Web por OPDS.
// La contraseña de Calibre-Web se guarda cifrada igual que la de música y nunca sale del servidor.
import { createHash } from "node:crypto";
import { mkdirSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { DATA_DIR, db } from "./db.js";
import { cifrar, descifrar } from "./musica.js";
import * as diario from "./diario.js";

export interface LibroResultado { extId: string; titulo: string; autor: string; anio: number; poster: string | null; sinopsis: string; isbn: string; paginas: number }

const leer = (k: string) => (db.prepare("SELECT value FROM settings WHERE key = ?").get(k) as { value: string } | undefined)?.value;
const escribir = (k: string, v: string) => db.prepare("INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value").run(k, v);

// ---------- Búsqueda ----------
const anioDe = (f?: string) => { const n = parseInt((f ?? "").slice(0, 4), 10); return Number.isFinite(n) ? n : 0; };
const https = (u?: string | null) => (u ? u.replace(/^http:\/\//, "https://") : null);

export const claveGoogle = (): string => { const c = leer("gbooks_clave"); return c ? descifrar(c) ?? "" : ""; };
export function guardarClaveGoogle(c: string) {
  const l = c.trim();
  if (!l) db.prepare("DELETE FROM settings WHERE key = 'gbooks_clave'").run(); else escribir("gbooks_clave", cifrar(l));
}

/** Convierte la respuesta de Google Books (`volumes`) en resultados. */
export function resultadosGoogle(j: any): LibroResultado[] {
  return ((j?.items ?? []) as any[]).map((v) => {
    const i = v.volumeInfo ?? {};
    const isbn = ((i.industryIdentifiers ?? []) as any[]).find((x) => x.type === "ISBN_13")?.identifier ?? ((i.industryIdentifiers ?? []) as any[])[0]?.identifier ?? "";
    return {
      extId: isbn ? `isbn:${isbn}` : `gb:${v.id}`, titulo: String([i.title, i.subtitle].filter(Boolean).join(": ")), autor: ((i.authors ?? []) as string[]).join(", "),
      anio: anioDe(i.publishedDate), poster: https(i.imageLinks?.thumbnail ?? i.imageLinks?.smallThumbnail), sinopsis: String(i.description ?? "").replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim(),
      isbn: String(isbn), paginas: Number(i.pageCount) || 0,
    };
  }).filter((r) => r.titulo);
}

export function resultadosOpenLibrary(j: any): LibroResultado[] {
  return ((j?.docs ?? []) as any[]).slice(0, 20).map((d) => {
    const isbn = ((d.isbn ?? []) as string[]).find((x) => x.length === 13) ?? ((d.isbn ?? []) as string[])[0] ?? "";
    return {
      extId: isbn ? `isbn:${isbn}` : `ol:${d.key}`, titulo: String(d.title ?? ""), autor: ((d.author_name ?? []) as string[]).join(", "), anio: Number(d.first_publish_year) || 0,
      poster: d.cover_i ? `https://covers.openlibrary.org/b/id/${d.cover_i}-M.jpg` : null, sinopsis: "", isbn: String(isbn), paginas: Number(d.number_of_pages_median) || 0,
    };
  }).filter((r) => r.titulo);
}

const sinDup = (rs: LibroResultado[]) => { const v = new Set<string>(); return rs.filter((r) => { const k = `${r.titulo.toLowerCase()}|${r.autor.toLowerCase()}`; if (v.has(k)) return false; v.add(k); return true; }); };

/** Cómo se pregunta: un ISBN se busca como tal; lo demás, tal cual (en castellano y sin filtro de idioma) y además por el título. */
export function consultasGoogle(texto: string): { q: string; soloEs: boolean }[] {
  const isbn = texto.replace(/[\s-]/g, "");
  if (/^(\d{13}|\d{9}[\dXx])$/.test(isbn)) return [{ q: `isbn:${isbn}`, soloEs: false }];
  return [{ q: `intitle:${texto}`, soloEs: false }, { q: texto, soloEs: true }, { q: texto, soloEs: false }];
}

export interface Busqueda { resultados: LibroResultado[]; aviso: string }

export async function buscar(q: string): Promise<Busqueda> {
  const texto = q.trim();
  if (!texto) return { resultados: [], aviso: "" };
  const out: LibroResultado[] = [];
  const fallos = new Map<string, string>();
  for (const c of consultasGoogle(texto)) {
    try {
      const u = new URL("https://www.googleapis.com/books/v1/volumes");
      u.searchParams.set("q", c.q); u.searchParams.set("maxResults", "20"); u.searchParams.set("printType", "books");
      if (c.soloEs) u.searchParams.set("langRestrict", "es");
      const k = claveGoogle(); if (k) u.searchParams.set("key", k);
      const r = await fetch(u, { signal: AbortSignal.timeout(15_000) });
      if (r.ok) out.push(...resultadosGoogle(await r.json()));
      else fallos.set("Google Books", motivo(r.status));
    } catch { fallos.set("Google Books", "no responde"); }
  }
  if (out.length < 8) {
    try {
      const u = new URL("https://openlibrary.org/search.json");
      const isbn = texto.replace(/[\s-]/g, "");
      if (/^(\d{13}|\d{9}[\dXx])$/.test(isbn)) u.searchParams.set("isbn", isbn); else { u.searchParams.set("q", texto); u.searchParams.set("language", "spa"); }
      u.searchParams.set("limit", "20"); u.searchParams.set("fields", "key,title,author_name,first_publish_year,cover_i,isbn,number_of_pages_median");
      const r = await fetch(u, { signal: AbortSignal.timeout(15_000) });
      if (r.ok) out.push(...resultadosOpenLibrary(await r.json()));
      else fallos.set("Open Library", motivo(r.status));
    } catch { fallos.set("Open Library", "no responde"); }
  }
  const aviso = [...fallos].map(([f, m]) => `${f}: ${m}`).join(" · ");
  if (!out.length && aviso) throw new Error(`No he podido buscar libros. ${aviso}`);
  return { resultados: sinDup(out), aviso };
}

/** El porqué en cristiano de un error de una fuente de libros. */
export const motivo = (codigo: number) => codigo === 429 ? "cupo agotado (error 429); pon tu clave en Ajustes → Libros" : codigo === 400 || codigo === 403 ? `no acepta la clave (error ${codigo})` : `error ${codigo}`;

// ---------- Calibre-Web (OPDS) ----------
export interface LibroCalibre { extId: string; titulo: string; autor: string; anio: number; poster: string | null; sinopsis: string; leido: boolean }

const ent = (s: string) => s.replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&#(\d+);/g, (_, n) => String.fromCodePoint(Number(n))).replace(/&amp;/g, "&");
const etiqueta = (x: string, t: string) => { const m = x.match(new RegExp(`<${t}(?:\\s[^>]*)?>([\\s\\S]*?)</${t}>`, "i")); return m ? ent(m[1].replace(/<!\[CDATA\[|\]\]>/g, "").trim()) : ""; };

/** Lee una página de un catálogo OPDS: sus libros y la dirección de la página siguiente. */
export function parseOpds(xml: string, base: string): { libros: Omit<LibroCalibre, "leido">[]; siguiente: string | null } {
  const abs = (h: string) => { try { return new URL(ent(h), base).toString(); } catch { return ent(h); } };
  const libros: Omit<LibroCalibre, "leido">[] = [];
  for (const m of xml.matchAll(/<entry[\s>][\s\S]*?<\/entry>/gi)) {
    const e = m[0];
    if (!/opds-spec\.org\/acquisition/i.test(e)) continue; // las carpetas (autores, series…) no son libros
    const titulo = etiqueta(e, "title"); if (!titulo) continue;
    const id = etiqueta(e, "id");
    const autor = etiqueta(etiqueta(e, "author") ? e.match(/<author[\s\S]*?<\/author>/i)![0] : "", "name");
    const enlaces = [...e.matchAll(/<link\b[^>]*>/gi)].map((l) => l[0]);
    const img = enlaces.find((l) => /rel="http:\/\/opds-spec\.org\/image"/i.test(l)) ?? enlaces.find((l) => /rel="http:\/\/opds-spec\.org\/image\/thumbnail"/i.test(l)) ?? "";
    const href = img.match(/href="([^"]+)"/i)?.[1];
    const fecha = etiqueta(e, "published") || etiqueta(e, "dcterms:issued") || etiqueta(e, "updated");
    libros.push({ extId: `calibre:${id || titulo}`, titulo, autor, anio: fecha && !fecha.startsWith("0101") ? anioDe(fecha) : 0, poster: href ? abs(href) : null,
      sinopsis: (etiqueta(e, "summary") || etiqueta(e, "content")).replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim() });
  }
  const sig = [...xml.matchAll(/<link\b[^>]*>/gi)].map((l) => l[0]).find((l) => /rel="next"/i.test(l))?.match(/href="([^"]+)"/i)?.[1];
  return { libros, siguiente: sig ? abs(sig) : null };
}

export interface AjustesCalibre { url: string; urlFuera: string; usuario: string; tieneClave: boolean; ultima: number; ultimoDetalle: string }
export const ajustesCalibre = (): AjustesCalibre => ({
  url: leer("calibre_url") ?? "", urlFuera: leer("calibre_url_fuera") ?? "", usuario: leer("calibre_usuario") ?? "", tieneClave: !!leer("calibre_clave"),
  ultima: Number(leer("calibre_ultima") ?? 0), ultimoDetalle: leer("calibre_detalle") ?? "",
});
export function guardarCalibre(b: Record<string, unknown>) {
  const limpia = (x: unknown) => String(x ?? "").trim().replace(/\/+$/, "").replace(/\/opds$/i, "");
  if (typeof b.url === "string") escribir("calibre_url", limpia(b.url));
  if (typeof b.url_fuera === "string") escribir("calibre_url_fuera", limpia(b.url_fuera));
  if (typeof b.usuario === "string") escribir("calibre_usuario", b.usuario.trim());
  if (typeof b.clave === "string" && b.clave !== "") escribir("calibre_clave", cifrar(b.clave));
}

async function pedir(url: string, usuario: string, clave: string): Promise<string> {
  const headers: Record<string, string> = { Accept: "application/atom+xml, application/xml, text/xml" };
  if (usuario) headers.Authorization = "Basic " + Buffer.from(`${usuario}:${clave}`).toString("base64");
  const r = await fetch(url, { headers, signal: AbortSignal.timeout(30_000) });
  if (r.status === 401) throw new Error("Calibre-Web no acepta el usuario o la contraseña");
  if (!r.ok) throw new Error(`Calibre-Web respondió ${r.status} en ${new URL(url).pathname}`);
  return r.text();
}

async function recorrer(base: string, ruta: string, usuario: string, clave: string, tope = 200): Promise<Omit<LibroCalibre, "leido">[]> {
  const out: Omit<LibroCalibre, "leido">[] = []; let url: string | null = base + ruta; let n = 0;
  while (url && n++ < tope) {
    const { libros, siguiente } = parseOpds(await pedir(url, usuario, clave), url);
    out.push(...libros);
    url = siguiente && siguiente !== url ? siguiente : null;
  }
  return out;
}

/** Todos los libros de Calibre-Web, marcando los leídos (por el usuario con el que se conecta). */
export async function leerCalibre(base: string, usuario: string, clave: string): Promise<{ libros: LibroCalibre[]; avisos: string[] }> {
  const avisos: string[] = [];
  const todos = await recorrer(base, "/opds/books/letter/00", usuario, clave);
  let leidos = new Set<string>();
  try { leidos = new Set((await recorrer(base, "/opds/readbooks", usuario, clave)).map((l) => l.extId)); }
  catch (e) { avisos.push(`No he podido leer la lista de leídos (${(e as Error).message}); todos entran como «Quiero leer»`); }
  return { libros: todos.map((l) => ({ ...l, leido: leidos.has(l.extId) })), avisos };
}

/** Las carátulas de Calibre-Web piden usuario y contraseña (y a veces solo se ven desde casa): se bajan aquí y se guardan en DATA_DIR/portadas. */
export const CARPETA_PORTADAS = join(DATA_DIR, "portadas");
export async function guardarPortada(url: string, usuario: string, clave: string): Promise<string | null> {
  try {
    const headers: Record<string, string> = {};
    if (usuario) headers.Authorization = "Basic " + Buffer.from(`${usuario}:${clave}`).toString("base64");
    const r = await fetch(url, { headers, signal: AbortSignal.timeout(20_000) });
    const tipo = r.headers.get("content-type") ?? "";
    if (!r.ok || !tipo.startsWith("image/")) return null;
    const buf = Buffer.from(await r.arrayBuffer());
    if (buf.length < 200 || buf.length > 8_000_000) return null;
    const nombre = createHash("sha1").update(url).digest("hex").slice(0, 20) + (tipo.includes("png") ? ".png" : ".jpg");
    mkdirSync(CARPETA_PORTADAS, { recursive: true });
    writeFileSync(join(CARPETA_PORTADAS, nombre), buf);
    return `/api/portadas/${nombre}`;
  } catch { return null; }
}

/** Añade al diario lo que falte; lo que ya está no se toca (notas, fechas, comentarios). */
export function volcarCalibre(libros: LibroCalibre[]): { nuevos: number; existentes: number } {
  let nuevos = 0, existentes = 0;
  for (const l of libros) {
    const antes = db.prepare("SELECT id, poster FROM media_items WHERE tipo = 'book' AND (ext_id = ? OR (lower(titulo) = lower(?) AND lower(autor) = lower(?)))").get(l.extId, l.titulo, l.autor) as { id: number; poster: string | null } | undefined;
    if (antes) {
      // Solo se rellena el hueco de la carátula (la de Calibre-Web que no se veía); nada más se toca
      if (l.poster?.startsWith("/api/portadas/") && (!antes.poster || /^https?:/.test(antes.poster))) db.prepare("UPDATE media_items SET poster = ? WHERE id = ?").run(l.poster, antes.id);
      existentes++; continue;
    }
    diario.crear({ tipo: "book", titulo: l.titulo, autor: l.autor, anio: l.anio, poster: l.poster, sinopsis: l.sinopsis, ext_id: l.extId,
      estado: l.leido ? "visto" : "pendiente", visto_en: 0 });
    nuevos++;
  }
  return { nuevos, existentes };
}

export async function importarCalibre(origen: "casa" | "fuera" | "auto" = "auto") {
  const a = ajustesCalibre();
  const clave = (() => { const c = leer("calibre_clave"); return c ? descifrar(c) ?? "" : ""; })();
  const bases = origen === "casa" ? [a.url] : origen === "fuera" ? [a.urlFuera] : [a.url, a.urlFuera];
  const intentos = bases.filter(Boolean);
  if (!intentos.length) throw new Error("Falta la dirección de Calibre-Web (Ajustes → Libros)");
  let ultimo: Error | null = null;
  for (const b of intentos) {
    try {
      const { libros, avisos } = await leerCalibre(b, a.usuario, clave);
      // Carátulas: solo las que faltan (libros nuevos o sin carátula visible), de 4 en 4
      const faltan = libros.filter((l) => {
        if (!l.poster) return false;
        const f = db.prepare("SELECT poster FROM media_items WHERE tipo = 'book' AND (ext_id = ? OR (lower(titulo) = lower(?) AND lower(autor) = lower(?)))").get(l.extId, l.titulo, l.autor) as { poster: string | null } | undefined;
        return !f || !f.poster || /^https?:/.test(f.poster);
      });
      let k = 0, sinPortada = 0;
      await Promise.all(Array.from({ length: 4 }, async () => { while (k < faltan.length) { const l = faltan[k++]; const g = await guardarPortada(l.poster!, a.usuario, clave); if (!g) sinPortada++; l.poster = g; } }));
      if (sinPortada) avisos.push(`${sinPortada} carátulas no se han podido bajar de Calibre-Web.`);
      for (const l of libros) if (l.poster && !l.poster.startsWith("/api/portadas/")) l.poster = null;
      const r = volcarCalibre(libros);
      const detalle = `${libros.length} libros en Calibre-Web: ${r.nuevos} nuevos, ${r.existentes} ya estaban.${avisos.length ? " " + avisos.join(" ") : ""}`;
      escribir("calibre_ultima", String(Date.now())); escribir("calibre_detalle", detalle);
      return { ...r, total: libros.length, avisos };
    } catch (e) { ultimo = e as Error; }
  }
  throw ultimo ?? new Error("No he podido conectar con Calibre-Web");
}

/** Importación periódica opcional (0 = nunca, 7 = semanal, 30 = mensual). */
export function iniciarAuto() {
  setInterval(() => {
    const dias = Number(leer("calibre_auto") ?? 0);
    if (!dias || !ajustesCalibre().url && !ajustesCalibre().urlFuera) return;
    if (Date.now() - Number(leer("calibre_ultima") ?? 0) < dias * 86_400_000) return;
    importarCalibre().catch(() => {});
  }, 3_600_000).unref();
}
export const autoDias = () => Number(leer("calibre_auto") ?? 0);
export const guardarAuto = (d: number) => escribir("calibre_auto", String([0, 7, 30].includes(d) ? d : 0));

// ---------- Discos (MusicBrainz, solo consulta; búsqueda «Fuera») ----------
export interface DiscoResultado { id: string; titulo: string; artista: string; anio: number; tipo: string; caratula: string }
export function resultadosDiscos(j: any): DiscoResultado[] {
  return ((j?.["release-groups"] ?? []) as any[]).slice(0, 20).map((g) => ({
    id: String(g.id), titulo: String(g.title ?? ""), artista: ((g["artist-credit"] ?? []) as any[]).map((a) => a.name).join(", "), anio: anioDe(g["first-release-date"]),
    tipo: String(g["primary-type"] ?? ""), caratula: `https://coverartarchive.org/release-group/${g.id}/front-250`,
  })).filter((d) => d.titulo);
}
export async function buscarDiscos(q: string): Promise<DiscoResultado[]> {
  const u = new URL("https://musicbrainz.org/ws/2/release-group"); u.searchParams.set("query", q.trim()); u.searchParams.set("fmt", "json"); u.searchParams.set("limit", "20");
  const r = await fetch(u, { headers: { "User-Agent": "Mementos/0.22 (mementos@dagarin.com)" }, signal: AbortSignal.timeout(15_000) });
  if (!r.ok) throw new Error(`MusicBrainz respondió ${r.status}`);
  return resultadosDiscos(await r.json());
}
