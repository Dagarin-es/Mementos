// Historial antiguo de Spotify («historial de reproducción ampliado»): se lee el .zip que Spotify entrega y cada canción
// de 30 s o más pasa a music_listens con un id «sp:…». Solo añade: repetir la importación no duplica nada.
// No se guarda la dirección IP ni ningún otro dato del fichero.
import { inflateRawSync } from "node:zlib";
import { db } from "./db.js";

export interface Escucha { id: string; title: string; artist: string; album: string; at: number; ms: number }

/** Lector mínimo de .zip (métodos 0 y 8), para no añadir dependencias. */
export function leerZip(z: Buffer, quiero: (nombre: string) => boolean): { nombre: string; datos: Buffer }[] {
  let fin = -1;
  for (let i = z.length - 22; i >= Math.max(0, z.length - 66_000); i--) if (z.readUInt32LE(i) === 0x06054b50) { fin = i; break; }
  if (fin < 0) throw new Error("El fichero no es un .zip");
  const n = z.readUInt16LE(fin + 10);
  let p = z.readUInt32LE(fin + 16);
  const out: { nombre: string; datos: Buffer }[] = [];
  let total = 0;
  for (let i = 0; i < n; i++) {
    if (p + 46 > z.length || z.readUInt32LE(p) !== 0x02014b50) throw new Error("El .zip está dañado");
    const metodo = z.readUInt16LE(p + 10), comprimido = z.readUInt32LE(p + 20), ln = z.readUInt16LE(p + 28);
    const nombre = z.toString("utf8", p + 46, p + 46 + ln), local = z.readUInt32LE(p + 42);
    p += 46 + ln + z.readUInt16LE(p + 30) + z.readUInt16LE(p + 32);
    if (!quiero(nombre)) continue;
    const ini = local + 30 + z.readUInt16LE(local + 26) + z.readUInt16LE(local + 28);
    const bruto = z.subarray(ini, ini + comprimido);
    const datos = metodo === 0 ? bruto : metodo === 8 ? inflateRawSync(bruto, { maxOutputLength: 80_000_000 }) : null;
    if (!datos) throw new Error("El .zip usa una compresión que no se entiende");
    total += datos.length;
    if (total > 600_000_000) throw new Error("El .zip es demasiado grande");
    out.push({ nombre, datos });
  }
  return out;
}

const AMPLIADO = /(^|\/)(Streaming_History_Audio[^/]*|endsong[^/]*)\.json$/i;
const CORTO = /(^|\/)StreamingHistory(_music)?_?\d*\.json$/i;

export function leerHistorial(zip: Buffer): Escucha[] {
  const ficheros = leerZip(zip, (n) => AMPLIADO.test(n) || CORTO.test(n)).filter((f) => AMPLIADO.test(f.nombre));
  if (!ficheros.length) throw new Error("Ese .zip no trae el «historial de reproducción ampliado». El paquete normal solo tiene el último año: pide el ampliado.");
  const vistas = new Map<string, Escucha>();
  for (const f of ficheros) {
    for (const r of JSON.parse(f.datos.toString("utf8")) as Record<string, unknown>[]) {
      const title = r.master_metadata_track_name, ms = Number(r.ms_played) || 0, at = Date.parse(String(r.ts ?? ""));
      if (typeof title !== "string" || !title || ms < 30_000 || !(at > 0)) continue;
      const artist = String(r.master_metadata_album_artist_name ?? ""), album = String(r.master_metadata_album_album_name ?? "");
      const uri = String(r.spotify_track_uri ?? "").split(":").pop();
      const id = `sp:${uri || `${artist}|${title}`}`.slice(0, 200);
      vistas.set(`${id}\u0001${at}`, { id, title: title.slice(0, 300), artist: artist.slice(0, 300), album: album.slice(0, 300), at, ms: Math.min(ms, 3_600_000) });
    }
  }
  return [...vistas.values()].sort((a, b) => a.at - b.at);
}

export const importadas = () => db.prepare("SELECT song_id AS id, title, artist, album, at, ms FROM music_listens WHERE (song_id LIKE 'sp:%' OR song_id LIKE 'nd:%') ORDER BY at").all() as unknown as Escucha[];
/** Para que la app sepa de un vistazo si tiene lo mismo que el servidor. */
export const resumen = () => db.prepare("SELECT COUNT(*) AS n, COALESCE(SUM(at / 1000), 0) AS s FROM music_listens WHERE (song_id LIKE 'sp:%' OR song_id LIKE 'nd:%')").get() as { n: number; s: number };

/** Añade las que falten; devuelve cuántas eran nuevas. */
export function guardar(l: Escucha[]): number {
  const ya = new Set(importadas().map((m) => `${m.id}\u0001${m.at}`));
  const ins = db.prepare("INSERT INTO music_listens (song_id, title, artist, album, at, ms) VALUES (?, ?, ?, ?, ?, ?)");
  let n = 0;
  db.exec("BEGIN");
  try {
    for (const m of l) {
      const k = `${m.id}\u0001${m.at}`;
      if (ya.has(k) || !/^(sp|nd):/.test(String(m.id)) || !(Number(m.at) > 0)) continue;
      ya.add(k); n++;
      ins.run(String(m.id), String(m.title ?? ""), String(m.artist ?? ""), String(m.album ?? ""), Number(m.at), Number(m.ms) || 0);
    }
    db.exec("COMMIT");
  } catch (e) { db.exec("ROLLBACK"); throw e; }
  quitarRepetidas();
  return n;
}

/**
 * Una escucha traída de Navidrome («nd:») que Mementos ya había apuntado por su cuenta (misma canción, con menos de un minuto
 * de diferencia) sobra. Se repasa al importar y al sincronizar, porque la propia puede llegar después desde el móvil.
 */
export function quitarRepetidas(): number {
  return Number(db.prepare(`DELETE FROM music_listens WHERE song_id LIKE 'nd:%' AND EXISTS (SELECT 1 FROM music_listens r
    WHERE r.at BETWEEN music_listens.at - 60000 AND music_listens.at + 60000 AND r.song_id = substr(music_listens.song_id, 4))`).run().changes);
}
