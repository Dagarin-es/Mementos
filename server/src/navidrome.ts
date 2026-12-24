// Historial antiguo de Navidrome: cada escucha que tenga apuntada pasa a music_listens con un id «nd:<canción>», contando la
// canción entera (Navidrome no guarda cuánto se escuchó). Solo añade: no repite las que Mementos ya apuntó, ni al importar dos veces.
// Viaja al móvil por el mismo canal que lo importado de Spotify.
import { db } from "./db.js";
import * as musica from "./musica.js";
import * as spotify from "./spotify.js";
import { pool } from "./store.js";

export interface Estado { enMarcha: boolean; paso: string; nuevas?: number; total?: number; sinCancion?: number; error?: string }
let estado: Estado = { enMarcha: false, paso: "" };
export const leer = () => estado;

interface Ficha { title: string; artist: string; album: string; duration: number }
const ficha = async (id: string): Promise<Ficha | null> => {
  try {
    const s = (await musica.subsonicJson("getSong", { id })).song;
    return s ? { title: String(s.title ?? ""), artist: String(s.artist ?? ""), album: String(s.album ?? ""), duration: Number(s.duration) || 0 } : null;
  } catch { return null; }
};

export async function importar(pedir = musica.historialNavidrome, buscar = ficha): Promise<Estado> {
  estado = { enMarcha: true, paso: "Leyendo el historial…" };
  try {
    const todas = (await pedir()).filter((s) => s.mediaFileId && s.submissionTime > 0);
    // Las que ya están (apuntadas por Mementos o importadas antes) ni se preguntan
    const ya = db.prepare("SELECT 1 FROM music_listens WHERE at BETWEEN ? AND ? AND (song_id = ? OR song_id = ?)");
    const faltan = todas.filter((s) => !ya.get(s.submissionTime * 1000 - 60_000, s.submissionTime * 1000 + 60_000, s.mediaFileId, `nd:${s.mediaFileId}`));
    const ids = [...new Set(faltan.map((s) => s.mediaFileId))];
    const fichas = new Map<string, Ficha>();
    let hechas = 0, fallos = 0;
    await pool(ids, 6, async (id) => {
      if (fallos >= 20 && !fichas.size) return; // el servidor no contesta: no insistir
      const f = await buscar(id);
      if (f) fichas.set(id, f); else fallos++;
      estado = { enMarcha: true, paso: `Mirando las canciones: ${++hechas} de ${ids.length}` };
    });
    if (fallos >= 20 && !fichas.size) throw new Error("No se ha podido leer ninguna canción del servidor de música");
    const nuevas = spotify.guardar(faltan.filter((s) => fichas.has(s.mediaFileId)).map((s) => {
      const f = fichas.get(s.mediaFileId)!;
      return { id: `nd:${s.mediaFileId}`, title: f.title, artist: f.artist, album: f.album, at: s.submissionTime * 1000, ms: f.duration * 1000 };
    }));
    estado = { enMarcha: false, paso: "", nuevas, total: todas.length, sinCancion: faltan.filter((s) => !fichas.has(s.mediaFileId)).length };
  } catch (e) {
    estado = { enMarcha: false, paso: "", error: (e as Error).message };
  }
  return estado;
}
