// Base de datos SQLite (un fichero en DATA_DIR). Usa el módulo sqlite que trae Node, sin dependencias nativas.
import { DatabaseSync } from "node:sqlite";
import { mkdirSync } from "node:fs";
import { join } from "node:path";

export const DATA_DIR = process.env.DATA_DIR ?? join(process.cwd(), "data");
mkdirSync(DATA_DIR, { recursive: true });

export const db = new DatabaseSync(join(DATA_DIR, "mementos.db"));
db.exec("PRAGMA journal_mode = WAL; PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 5000;");

// Migraciones: cada entrada se aplica una vez, en orden. Nunca cambiar una ya publicada; añadir otra.
const MIGRATIONS: string[] = [
  `CREATE TABLE users (
     id INTEGER PRIMARY KEY, name TEXT NOT NULL UNIQUE COLLATE NOCASE, hash TEXT NOT NULL, created_at INTEGER NOT NULL);
   CREATE TABLE sessions (
     token_hash TEXT PRIMARY KEY, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
     created_at INTEGER NOT NULL, last_seen INTEGER NOT NULL);
   CREATE TABLE podcasts (
     id INTEGER PRIMARY KEY, feed_url TEXT NOT NULL UNIQUE, title TEXT NOT NULL, author TEXT, description TEXT,
     image_url TEXT, link TEXT, added_at INTEGER NOT NULL, refreshed_at INTEGER, last_error TEXT);
   CREATE TABLE episodes (
     id INTEGER PRIMARY KEY, podcast_id INTEGER NOT NULL REFERENCES podcasts(id) ON DELETE CASCADE,
     guid TEXT NOT NULL, title TEXT NOT NULL, description TEXT, pub_date INTEGER NOT NULL DEFAULT 0,
     audio_url TEXT NOT NULL, image_url TEXT, duration_sec INTEGER NOT NULL DEFAULT 0, chapters_url TEXT,
     chapters_json TEXT, position_ms INTEGER NOT NULL DEFAULT 0, played INTEGER NOT NULL DEFAULT 0,
     updated_at INTEGER NOT NULL DEFAULT 0, UNIQUE (podcast_id, guid));
   CREATE INDEX episodes_by_podcast ON episodes (podcast_id, pub_date);
   CREATE TABLE lists (id INTEGER PRIMARY KEY, name TEXT NOT NULL);
   CREATE TABLE list_podcasts (
     list_id INTEGER NOT NULL REFERENCES lists(id) ON DELETE CASCADE,
     podcast_id INTEGER NOT NULL REFERENCES podcasts(id) ON DELETE CASCADE,
     PRIMARY KEY (list_id, podcast_id));`,
  // 0.4: Novedades (episodios nuevos que van llegando) y si cada podcast entra en ellas.
  `ALTER TABLE podcasts ADD COLUMN in_news INTEGER NOT NULL DEFAULT 1;
   ALTER TABLE episodes ADD COLUMN is_new INTEGER NOT NULL DEFAULT 0;
   CREATE INDEX episodes_new ON episodes (podcast_id) WHERE is_new = 1;`,
  // 0.6: estadísticas de escucha (tiempo escuchado de verdad por día y episodio; episodios escuchados enteros).
  `CREATE TABLE listen_time (
     day TEXT NOT NULL, episode_id INTEGER NOT NULL, podcast_id INTEGER NOT NULL, ms INTEGER NOT NULL DEFAULT 0,
     PRIMARY KEY (day, episode_id));
   CREATE TABLE completions (id INTEGER PRIMARY KEY, episode_id INTEGER NOT NULL, podcast_id INTEGER NOT NULL, at INTEGER NOT NULL);`,
  // 0.8: corazón (episodios que te gustan)
  `ALTER TABLE episodes ADD COLUMN liked INTEGER NOT NULL DEFAULT 0;`,
  // 0.9: etiquetas Podcasting 2.0 y datos del feed (JSON), fecha de escucha (solo si se escucha de verdad) y transcripción guardada.
  `ALTER TABLE podcasts ADD COLUMN tags_json TEXT;
   ALTER TABLE episodes ADD COLUMN tags_json TEXT;
   ALTER TABLE episodes ADD COLUMN listened_at INTEGER NOT NULL DEFAULT 0;
   ALTER TABLE episodes ADD COLUMN transcript_json TEXT;
   UPDATE episodes SET listened_at = COALESCE((SELECT MAX(at) FROM completions c WHERE c.episode_id = episodes.id), 0) WHERE played = 1;`,
  // 0.10: ajustes del servidor (configuración de la música; la contraseña va cifrada).
  `CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL);`,
  // 0.12: estadísticas de música de la web (la app guarda las suyas en el móvil).
  `CREATE TABLE music_stats (
     song_id TEXT PRIMARY KEY, title TEXT NOT NULL, artist TEXT NOT NULL DEFAULT '', album TEXT NOT NULL DEFAULT '',
     plays INTEGER NOT NULL DEFAULT 0, last_played INTEGER NOT NULL DEFAULT 0, listened_ms INTEGER NOT NULL DEFAULT 0);`,
  // 0.14: quitar un episodio de «Seguir escuchando» sin perder la posición (vuelve a salir al reproducirlo).
  `ALTER TABLE episodes ADD COLUMN cont_oculto INTEGER NOT NULL DEFAULT 0;`,
  // 0.16: valoración de 0,5 a 10 (0 = sin nota) de episodios y canciones. Las canciones guardan lo justo para listarlas.
  `ALTER TABLE episodes ADD COLUMN rating REAL NOT NULL DEFAULT 0;
   CREATE TABLE music_ratings (
     song_id TEXT PRIMARY KEY, rating REAL NOT NULL, title TEXT NOT NULL DEFAULT '', artist TEXT NOT NULL DEFAULT '',
     album TEXT NOT NULL DEFAULT '', album_id TEXT, cover TEXT, seconds INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL DEFAULT 0);`,
  // 0.17: diario de series y películas. `eps` = capítulos vistos de una serie, como lista JSON de "TxE" (temporada x capítulo).
  `CREATE TABLE media_items (
     id INTEGER PRIMARY KEY AUTOINCREMENT, tipo TEXT NOT NULL, tmdb_id INTEGER NOT NULL DEFAULT 0, titulo TEXT NOT NULL,
     anio INTEGER NOT NULL DEFAULT 0, poster TEXT, sinopsis TEXT NOT NULL DEFAULT '', estado TEXT NOT NULL DEFAULT 'pendiente',
     nota INTEGER NOT NULL DEFAULT 0, comentario TEXT NOT NULL DEFAULT '', visto_en INTEGER NOT NULL DEFAULT 0,
     eps TEXT NOT NULL DEFAULT '[]', total_eps INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL DEFAULT 0);
   CREATE INDEX media_items_tipo ON media_items (tipo, estado);`,
  // 0.18: corazón, día de estreno (YYYY-MM-DD) y fecha en que se vio cada capítulo (JSON {"TxE": ms}).
  `ALTER TABLE media_items ADD COLUMN liked INTEGER NOT NULL DEFAULT 0;
   ALTER TABLE media_items ADD COLUMN estreno TEXT NOT NULL DEFAULT '';
   ALTER TABLE media_items ADD COLUMN eps_fechas TEXT NOT NULL DEFAULT '{}';`,
  // 0.19: volver a ver (fechas extra de cada visionado, JSON [ms]) y cada escucha de música con su fecha (para el calendario y «Tu año»).
  `ALTER TABLE media_items ADD COLUMN revistas TEXT NOT NULL DEFAULT '[]';
   CREATE TABLE music_listens (
     id INTEGER PRIMARY KEY, song_id TEXT NOT NULL, title TEXT NOT NULL, artist TEXT NOT NULL DEFAULT '', album TEXT NOT NULL DEFAULT '', at INTEGER NOT NULL);
   CREATE INDEX music_listens_at ON music_listens (at);`,
  // 0.22: libros en el diario (tipo 'book'): autor y un id externo (ISBN o id de Google Books / Calibre) para no duplicar.
  `ALTER TABLE media_items ADD COLUMN autor TEXT NOT NULL DEFAULT '';
   ALTER TABLE media_items ADD COLUMN ext_id TEXT NOT NULL DEFAULT '';`,
  // 0.26: sincronización con la app: cómo quedaron los datos la última vez con cada dispositivo.
  `CREATE TABLE sync_bases (device TEXT NOT NULL, rev INTEGER NOT NULL, json TEXT NOT NULL, PRIMARY KEY (device, rev));`,
  // 0.26: lo que se pide una vez a TMDB y al servidor de música para la pantalla Mementos.
  `CREATE TABLE extra (clave TEXT PRIMARY KEY, json TEXT NOT NULL, at INTEGER NOT NULL);`,
  // 0.30: cuánto se escuchó de verdad (historial importado de Spotify).
  `ALTER TABLE music_listens ADD COLUMN ms INTEGER NOT NULL DEFAULT 0;`,
  // 0.36: la nota escrita de cada día (diario de Mementos). Texto vacío = borrada; `at` decide quién manda al sincronizar.
  `CREATE TABLE day_notes (dia TEXT PRIMARY KEY, texto TEXT NOT NULL, at INTEGER NOT NULL);`,
];

const current = (db.prepare("PRAGMA user_version").get() as { user_version: number }).user_version;
for (let v = current; v < MIGRATIONS.length; v++) {
  db.exec("BEGIN");
  try {
    db.exec(MIGRATIONS[v]);
    db.exec(`PRAGMA user_version = ${v + 1}`);
    db.exec("COMMIT");
  } catch (e) {
    db.exec("ROLLBACK");
    throw e;
  }
}

let txProfundidad = 0;
/** Transacción que se puede anidar: la interna se une a la externa (SQLite no admite BEGIN dentro de BEGIN). */
export function tx<T>(fn: () => T): T {
  if (txProfundidad > 0) return fn();
  db.exec("BEGIN");
  txProfundidad++;
  try {
    const r = fn();
    db.exec("COMMIT");
    return r;
  } catch (e) {
    db.exec("ROLLBACK");
    throw e;
  } finally {
    txProfundidad--;
  }
}
