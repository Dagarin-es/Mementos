// Exportar lo tuyo en formatos de otras aplicaciones. Funciones puras (mismas reglas que data/Exportar.kt).
import { crc32 } from "node:zlib";
import { diaEnEspana } from "./trakt.js";
import type { Item } from "./diario.js";

const dia = (t: number) => (t ? diaEnEspana(new Date(t).toISOString()) : "");
/** Una línea de CSV; se entrecomilla lo que lleva separador, comillas o saltos. */
export const fila = (celdas: (string | number)[], sep = ",") =>
  celdas.map((c) => { let s = String(c ?? ""); if (/^[=+\-@\t]/.test(s)) s = `'${s}`; return s.includes(sep) || /["\r\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s; }).join(sep);
const csv = (filas: (string | number)[][], sep = ",") => filas.map((f) => fila(f, sep)).join("\r\n") + "\r\n";

/** Letterboxd: películas vistas (con las veces que la has vuelto a ver). Nota de 10 (`Rating10`). */
export function letterboxd(items: Item[]): string {
  const filas: (string | number)[][] = [["tmdbID", "Title", "Year", "WatchedDate", "Rating10", "Rewatch", "Review"]];
  for (const x of items) {
    if (x.tipo !== "movie" || x.estado !== "visto") continue;
    const base = [x.tmdb_id || "", x.titulo, x.anio || ""];
    filas.push([...base, dia(x.visto_en), x.nota || "", "false", x.comentario ?? ""]);
    for (const r of x.revistas) filas.push([...base, dia(r), x.nota || "", "true", ""]);
  }
  return csv(filas);
}

/** CSV del importador de Trakt (app.trakt.tv/settings/data). Los capítulos van con el id de la serie + temporada y número
 *  (`media_type` hace que Trakt lo lea así). Trakt no importa las series dejadas. Una fila sin fecha, nota ni pendiente la
 *  daría por vista, así que nunca se escribe. */
export function trakt(items: Item[], ahora = Date.now()): string {
  const filas: (string | number)[][] = [["tmdb_id", "media_type", "title", "year", "season", "episode", "watched_at", "watchlisted_at", "rating"]];
  const cuando = (t: number) => (t ? new Date(t).toISOString() : "unknown");
  for (const x of items) {
    if (x.tipo !== "movie" && x.tipo !== "tv") continue;
    if (!x.tmdb_id && !x.anio) continue; // sin id ni año Trakt no puede saber cuál es
    const fila = (tipo: string, t: string | number, e: string | number, visto: string, pendiente: string, nota: string | number) =>
      filas.push([x.tmdb_id || "", tipo, x.titulo, x.anio || "", t, e, visto, pendiente, nota]);
    const pendiente = x.estado === "pendiente" ? new Date(x.updated_at || ahora).toISOString() : "";
    if (x.tipo === "movie") {
      if (x.estado === "visto") [x.visto_en, ...x.revistas].forEach((t, i) => fila("movie", "", "", cuando(t), "", i === 0 ? x.nota || "" : ""));
      else if (pendiente || x.nota) fila("movie", "", "", "", pendiente, x.nota || "");
    } else {
      for (const k of x.eps) {
        const [t, e] = k.split("x").map(Number);
        if (t && e) fila("episode", t, e, cuando(x.eps_fechas[k] ?? 0), "", "");
      }
      const enEspera = x.eps.length === 0 ? pendiente : "";
      if (x.nota || enEspera) fila("show", "", "", "", enEspera, x.nota || "");
    }
  }
  return csv(filas);
}

const ESTANTE: Record<string, string> = { visto: "read", viendo: "currently-reading", pendiente: "to-read", dejada: "did-not-finish" };
/** Formato de Goodreads (lo importa StoryGraph). La nota de 10 pasa a estrellas de 5. */
export function goodreads(items: Item[]): string {
  const filas: (string | number)[][] = [["Title", "Author", "ISBN", "ISBN13", "My Rating", "Date Read", "Date Added", "Bookshelves", "Exclusive Shelf", "My Review", "Read Count"]];
  for (const x of items) {
    if (x.tipo !== "book") continue;
    const isbn = String(x.ext_id ?? "").startsWith("isbn:") ? String(x.ext_id).slice(5) : "";
    const leidas = x.estado === "visto" ? 1 + x.revistas.length : 0;
    const fecha = x.estado === "visto" ? dia(Math.max(x.visto_en, ...x.revistas)).replace(/-/g, "/") : "";
    const estante = ESTANTE[x.estado] ?? "to-read";
    filas.push([x.titulo, x.autor ?? "", isbn.length === 10 ? isbn : "", isbn.length === 13 ? isbn : "", x.nota ? Math.max(1, Math.round(x.nota / 2)) : 0,
      fecha, (dia(x.visto_en || x.updated_at) || dia(Date.now())).replace(/-/g, "/"), estante, estante, x.comentario ?? "", leidas]);
  }
  return csv(filas);
}

export interface Escucha { at: number; tipo: "podcast" | "musica"; de: string; titulo: string; disco: string; minutos: number }
const ESTADOS: Record<string, Record<string, string>> = {
  tv: { pendiente: "Pendiente", viendo: "Viendo", visto: "Vista", dejada: "Dejada" },
  movie: { pendiente: "Pendiente", visto: "Vista" },
  book: { pendiente: "Quiero leer", viendo: "Leyendo", visto: "Leído", dejada: "Abandonado" },
};
/** Para Excel o Sheets en español: separado por punto y coma, con marca UTF-8. */
export function hojas(items: Item[], escuchas: Escucha[]): Record<string, string> {
  const hoja = (filas: (string | number)[][]) => "\uFEFF" + csv(filas, ";");
  const de = (tipo: string) => items.filter((x) => x.tipo === tipo).sort((a, b) => a.titulo.localeCompare(b.titulo, "es"));
  const estado = (x: Item) => ESTADOS[x.tipo]?.[x.estado] ?? x.estado;
  return {
    "series.csv": hoja([["Título", "Año", "Estado", "Capítulos vistos", "Capítulos", "Nota", "Comentario", "Terminada", "Id TMDB"],
      ...de("tv").map((x) => [x.titulo, x.anio || "", estado(x), x.eps.length, x.total_eps || "", x.nota || "", x.comentario ?? "", dia(x.visto_en), x.tmdb_id || ""])]),
    "capitulos.csv": hoja([["Serie", "Temporada", "Capítulo", "Visto"],
      ...de("tv").flatMap((x) => x.eps.map((k) => [x.titulo, ...k.split("x").map(Number), dia(x.eps_fechas[k] ?? 0)] as (string | number)[]))]),
    "peliculas.csv": hoja([["Título", "Año", "Estado", "Nota", "Comentario", "Vista", "Vuelta a ver", "Id TMDB"],
      ...de("movie").map((x) => [x.titulo, x.anio || "", estado(x), x.nota || "", x.comentario ?? "", dia(x.visto_en), x.revistas.map(dia).join(" "), x.tmdb_id || ""])]),
    "libros.csv": hoja([["Título", "Autor", "Año", "Estado", "Nota", "Comentario", "Leído"],
      ...de("book").map((x) => [x.titulo, x.autor ?? "", x.anio || "", estado(x), x.nota || "", x.comentario ?? "", dia(x.visto_en)])]),
    "escuchas.csv": hoja([["Fecha", "Tipo", "Podcast o artista", "Título", "Disco", "Minutos"],
      ...[...escuchas].sort((a, b) => a.at - b.at).map((e) => [dia(e.at), e.tipo === "musica" ? "Música" : "Podcast", e.de, e.titulo, e.disco, e.minutos || ""])]),
  };
}

export interface CancionLista { titulo: string; artista: string; album: string; segundos: number; ruta: string; sufijo: string }
const limpio = (s: string) => s.replace(/[\\/:*?"<>|\r\n]+/g, " ").trim();
export function m3u(canciones: CancionLista[]): string {
  return "#EXTM3U\n" + canciones.map((c) => `#EXTINF:${c.segundos || -1},${`${c.artista} - ${c.titulo}`.replace(/[\r\n]+/g, " ")}\n${c.ruta || `${limpio(c.artista)}/${limpio(c.album)}/${limpio(c.titulo)}.${c.sufijo || "mp3"}`}\n`).join("");
}
/** Un fichero por lista, sin repetir nombres. */
export function ficherosM3u(listas: { nombre: string; canciones: CancionLista[] }[]): Record<string, string> {
  const out: Record<string, string> = {};
  for (const l of listas) {
    const base = limpio(l.nombre) || "lista";
    let n = base, i = 2;
    while (out[`${n}.m3u8`] !== undefined) n = `${base} ${i++}`;
    out[`${n}.m3u8`] = m3u(l.canciones);
  }
  return out;
}

/** Zip sin comprimir (basta para unos pocos ficheros de texto). Nombres en UTF-8. */
export function zip(ficheros: Record<string, string>): Buffer {
  const locales: Buffer[] = [], central: Buffer[] = [];
  let pos = 0;
  for (const [nombre, texto] of Object.entries(ficheros)) {
    const n = Buffer.from(nombre, "utf8"), d = Buffer.from(texto, "utf8"), crc = crc32(d) >>> 0;
    const l = Buffer.alloc(30);
    l.writeUInt32LE(0x04034b50, 0); l.writeUInt16LE(20, 4); l.writeUInt16LE(0x0800, 6); l.writeUInt16LE(0x21, 12);
    l.writeUInt32LE(crc, 14); l.writeUInt32LE(d.length, 18); l.writeUInt32LE(d.length, 22); l.writeUInt16LE(n.length, 26);
    const c = Buffer.alloc(46);
    c.writeUInt32LE(0x02014b50, 0); c.writeUInt16LE(20, 4); c.writeUInt16LE(20, 6); c.writeUInt16LE(0x0800, 8); c.writeUInt16LE(0x21, 14);
    c.writeUInt32LE(crc, 16); c.writeUInt32LE(d.length, 20); c.writeUInt32LE(d.length, 24); c.writeUInt16LE(n.length, 28); c.writeUInt32LE(pos, 42);
    locales.push(l, n, d); central.push(c, n);
    pos += 30 + n.length + d.length;
  }
  const cd = Buffer.concat(central), fin = Buffer.alloc(22);
  fin.writeUInt32LE(0x06054b50, 0); fin.writeUInt16LE(central.length / 2, 8); fin.writeUInt16LE(central.length / 2, 10);
  fin.writeUInt32LE(cd.length, 12); fin.writeUInt32LE(pos, 16);
  return Buffer.concat([...locales, cd, fin]);
}
