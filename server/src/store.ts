// Repositorio: podcasts, episodios, listas. Todo pasa por aquí (igual que Repository.kt en la app).
import { db, tx } from "./db.js";
import { parseFeed, parseChapters, type Chapter, type ParsedFeed } from "./feed.js";
import { fetchText } from "./net.js";

export interface PodcastRow {
  id: number; feed_url: string; title: string; author: string | null; description: string | null;
  image_url: string | null; link: string | null; added_at: number; refreshed_at: number | null; last_error: string | null;
  in_news: number;
}

/** Un episodio es «nuevo» (está en Novedades) si llegó después de suscribirte, no lo has escuchado y su podcast entra en Novedades. */
const NEW_EP = "e.is_new = 1 AND e.played = 0";
/** Lo que llega con fecha de hace más de 30 días no cuenta como nuevo (feeds que cambian los identificadores, etc.). */
const NEW_MAX_AGE = 30 * 86400_000;

const EPISODE_COLS = `e.id, e.podcast_id, e.title, e.description, e.pub_date, e.audio_url, e.image_url, e.duration_sec,
  e.chapters_url IS NOT NULL AS has_chapters, e.position_ms, e.played, e.liked, e.updated_at, (${NEW_EP}) AS is_new`;

/** markNew: los episodios que entren ahora van a Novedades (no al suscribirse: el archivo antiguo no es nuevo). */
export function savePodcast(id: number, f: ParsedFeed, markNew = false): void {
  const now = Date.now();
  const p = getPodcast(id);
  const nuevo = (pub: number) => (markNew && p?.in_news && (!pub || pub > now - NEW_MAX_AGE) ? 1 : 0);
  tx(() => {
    db.prepare(
      "UPDATE podcasts SET title=?, author=?, description=?, image_url=?, link=?, refreshed_at=?, last_error=NULL WHERE id=?",
    ).run(f.title, f.author, f.description, f.imageUrl, f.link, now, id);
    const up = db.prepare(`INSERT INTO episodes (podcast_id, guid, title, description, pub_date, audio_url, image_url, duration_sec, chapters_url, updated_at, is_new)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT (podcast_id, guid) DO UPDATE SET title=excluded.title, description=excluded.description,
        pub_date=excluded.pub_date, audio_url=excluded.audio_url, image_url=excluded.image_url,
        duration_sec=excluded.duration_sec,
        chapters_json = CASE WHEN episodes.chapters_url IS excluded.chapters_url THEN episodes.chapters_json ELSE NULL END,
        chapters_url=excluded.chapters_url`);
    for (const e of f.episodes) {
      up.run(id, e.guid, e.title, e.description, e.pubDate, e.audioUrl, e.imageUrl, e.durationSec, e.chaptersUrl, now, nuevo(e.pubDate));
    }
  });
}

export async function addPodcast(url: string): Promise<PodcastRow> {
  url = url.trim();
  const existing = db.prepare("SELECT * FROM podcasts WHERE feed_url = ?").get(url) as PodcastRow | undefined;
  if (existing) return existing;
  const feed = parseFeed(await fetchText(url));
  const id = Number(
    db.prepare("INSERT INTO podcasts (feed_url, title, added_at) VALUES (?, ?, ?)").run(url, feed.title, Date.now()).lastInsertRowid,
  );
  savePodcast(id, feed);
  return getPodcast(id)!;
}

export function getPodcast(id: number): PodcastRow | undefined {
  return db.prepare("SELECT * FROM podcasts WHERE id = ?").get(id) as PodcastRow | undefined;
}

export async function refreshPodcast(id: number): Promise<void> {
  const p = getPodcast(id);
  if (!p) throw new Error("No existe ese podcast");
  try {
    savePodcast(id, parseFeed(await fetchText(p.feed_url)), true);
  } catch (e) {
    db.prepare("UPDATE podcasts SET last_error = ?, refreshed_at = ? WHERE id = ?").run(String((e as Error).message), Date.now(), id);
    throw e;
  }
}

/** Refresca todos, de cuatro en cuatro. Devuelve los que fallaron. */
export async function refreshAll(): Promise<{ id: number; title: string; error: string }[]> {
  const all = db.prepare("SELECT id, title FROM podcasts").all() as { id: number; title: string }[];
  const failed: { id: number; title: string; error: string }[] = [];
  await pool(all, 4, async (p) => {
    try {
      await refreshPodcast(p.id);
    } catch (e) {
      failed.push({ ...p, error: (e as Error).message });
    }
  });
  return failed;
}

export async function pool<T>(items: T[], n: number, fn: (t: T) => Promise<void>): Promise<void> {
  let i = 0;
  await Promise.all(Array.from({ length: Math.min(n, items.length) }, async () => {
    while (i < items.length) await fn(items[i++]);
  }));
}

export function listPodcasts(listId?: number) {
  const sql = `SELECT p.id, p.feed_url, p.title, p.author, p.image_url, p.description, p.last_error,
      p.in_news, (SELECT COUNT(*) FROM episodes e WHERE e.podcast_id = p.id AND ${NEW_EP}) AS nuevos,
      (SELECT COUNT(*) FROM episodes e WHERE e.podcast_id = p.id) AS total,
      (SELECT COUNT(*) FROM episodes e WHERE e.podcast_id = p.id AND e.played = 0) AS sin_escuchar,
      (SELECT MAX(pub_date) FROM episodes e WHERE e.podcast_id = p.id) AS latest
    FROM podcasts p ${listId ? "JOIN list_podcasts lp ON lp.podcast_id = p.id AND lp.list_id = ?" : ""}
    ORDER BY latest DESC`;
  return listId ? db.prepare(sql).all(listId) : db.prepare(sql).all();
}

export function deletePodcast(id: number): void {
  db.prepare("DELETE FROM podcasts WHERE id = ?").run(id);
}

export function episodes(podcastId: number) {
  return db.prepare(`SELECT ${EPISODE_COLS} FROM episodes e WHERE e.podcast_id = ? ORDER BY e.pub_date DESC, e.id DESC`).all(podcastId);
}

export function getEpisode(id: number) {
  return db.prepare(`SELECT ${EPISODE_COLS}, p.title AS podcast_title, p.image_url AS podcast_image
    FROM episodes e JOIN podcasts p ON p.id = e.podcast_id WHERE e.id = ?`).get(id);
}

/** Pone o quita el corazón de un episodio. */
export function setLiked(id: number, liked: boolean): void {
  db.prepare("UPDATE episodes SET liked = ? WHERE id = ?").run(liked ? 1 : 0, id);
}

/** Episodios con corazón, los más nuevos primero. */
export function likedEpisodes() {
  return db.prepare(`SELECT ${EPISODE_COLS}, p.title AS podcast_title, p.image_url AS podcast_image
    FROM episodes e JOIN podcasts p ON p.id = e.podcast_id WHERE e.liked = 1 ORDER BY e.pub_date DESC, e.id DESC`).all();
}

/** Episodios empezados y no terminados, el último escuchado primero. */
export function inProgress() {
  return db.prepare(`SELECT ${EPISODE_COLS}, p.title AS podcast_title, p.image_url AS podcast_image
    FROM episodes e JOIN podcasts p ON p.id = e.podcast_id
    WHERE e.position_ms > 0 AND e.played = 0 ORDER BY e.updated_at DESC LIMIT 12`).all();
}

export function setProgress(id: number, positionMs: number, played?: boolean): void {
  if (played === undefined) {
    db.prepare("UPDATE episodes SET position_ms = ?, updated_at = ? WHERE id = ?").run(Math.max(0, Math.round(positionMs)), Date.now(), id);
  } else {
    // Escuchado (o desmarcado a mano): en ambos casos deja de estar en Novedades
    db.prepare("UPDATE episodes SET position_ms = ?, played = ?, is_new = 0, updated_at = ? WHERE id = ?")
      .run(Math.max(0, Math.round(positionMs)), played ? 1 : 0, Date.now(), id);
  }
}

// ---------- Estadísticas de escucha ----------
/** Día local (YYYY-MM-DD) en la zona del servidor (TZ). */
export const diaLocal = (ms = Date.now()) => new Date(ms).toLocaleDateString("sv-SE");

/** Suma tiempo escuchado de verdad (no cuenta lo marcado a mano). */
export function addListening(episodeId: number, ms: number): void {
  ms = Math.round(ms);
  if (!(ms > 0)) return;
  const e = db.prepare("SELECT podcast_id FROM episodes WHERE id = ?").get(episodeId) as { podcast_id: number } | undefined;
  if (!e) return;
  db.prepare(`INSERT INTO listen_time (day, episode_id, podcast_id, ms) VALUES (?, ?, ?, ?)
    ON CONFLICT (day, episode_id) DO UPDATE SET ms = ms + excluded.ms`).run(diaLocal(), episodeId, e.podcast_id, ms);
}

/** Un episodio escuchado hasta el final (solo la primera vez que se termina). */
export function addCompletion(episodeId: number): void {
  const e = db.prepare("SELECT podcast_id, played FROM episodes WHERE id = ?").get(episodeId) as { podcast_id: number; played: number } | undefined;
  if (!e || e.played) return;
  db.prepare("INSERT INTO completions (episode_id, podcast_id, at) VALUES (?, ?, ?)").run(episodeId, e.podcast_id, Date.now());
}

export function stats() {
  const hoy = diaLocal();
  const hace7 = diaLocal(Date.now() - 6 * 86400_000);
  const sum = (where: string, ...args: string[]) =>
    (db.prepare(`SELECT COALESCE(SUM(ms), 0) AS n FROM listen_time ${where}`).get(...args) as { n: number }).n;
  const done = (desde: number) => (db.prepare("SELECT COUNT(*) AS n FROM completions WHERE at >= ?").get(desde) as { n: number }).n;
  const inicio7 = new Date(hace7 + "T00:00:00").getTime();
  return {
    hoy_ms: sum("WHERE day = ?", hoy),
    semana_ms: sum("WHERE day >= ?", hace7),
    total_ms: sum(""),
    terminados_semana: done(inicio7),
    terminados_total: done(0),
  };
}

// ---------- Novedades ----------
/** Los episodios nuevos de todos los podcasts (o de una lista), el más reciente primero. */
export function news(listId?: number) {
  const join = listId ? "JOIN list_podcasts lp ON lp.podcast_id = e.podcast_id AND lp.list_id = ?" : "";
  const sql = `SELECT ${EPISODE_COLS}, p.title AS podcast_title, p.image_url AS podcast_image
    FROM episodes e JOIN podcasts p ON p.id = e.podcast_id ${join}
    WHERE ${NEW_EP} ORDER BY e.pub_date DESC, e.id DESC LIMIT 500`;
  return listId ? db.prepare(sql).all(listId) : db.prepare(sql).all();
}

/** Contadores de lo nuevo: total, por lista y por podcast. */
export function counters() {
  const total = (db.prepare(`SELECT COUNT(*) AS n FROM episodes e WHERE ${NEW_EP}`).get() as { n: number }).n;
  const byList = db.prepare(`SELECT lp.list_id AS id, COUNT(*) AS n FROM episodes e
    JOIN list_podcasts lp ON lp.podcast_id = e.podcast_id WHERE ${NEW_EP} GROUP BY lp.list_id`).all() as { id: number; n: number }[];
  const byPodcast = db.prepare(`SELECT e.podcast_id AS id, COUNT(*) AS n FROM episodes e WHERE ${NEW_EP} GROUP BY e.podcast_id`)
    .all() as { id: number; n: number }[];
  return {
    novedades: total,
    listas: Object.fromEntries(byList.map((r) => [r.id, r.n])),
    podcasts: Object.fromEntries(byPodcast.map((r) => [r.id, r.n])),
  };
}

/** Quita un episodio de Novedades sin marcarlo como escuchado. */
export function dismissNew(episodeId: number): void {
  db.prepare("UPDATE episodes SET is_new = 0, updated_at = ? WHERE id = ?").run(Date.now(), episodeId);
}
/** Vacía Novedades (o las de una lista). */
export function dismissAllNew(listId?: number): void {
  if (listId) {
    db.prepare("UPDATE episodes SET is_new = 0 WHERE is_new = 1 AND podcast_id IN (SELECT podcast_id FROM list_podcasts WHERE list_id = ?)").run(listId);
  } else db.prepare("UPDATE episodes SET is_new = 0 WHERE is_new = 1").run();
}

/** «Marcar todo como escuchado» de un podcast. */
export function markPodcastPlayed(podcastId: number): void {
  db.prepare("UPDATE episodes SET played = 1, is_new = 0, position_ms = 0, updated_at = ? WHERE podcast_id = ? AND (played = 0 OR is_new = 1)")
    .run(Date.now(), podcastId);
}

/** Si el podcast entra en Novedades. Al quitarlo, sus episodios nuevos salen de Novedades. */
export function setInNews(podcastId: number, on: boolean): void {
  tx(() => {
    db.prepare("UPDATE podcasts SET in_news = ? WHERE id = ?").run(on ? 1 : 0, podcastId);
    if (!on) db.prepare("UPDATE episodes SET is_new = 0 WHERE podcast_id = ? AND is_new = 1").run(podcastId);
  });
}

export async function chapters(id: number): Promise<Chapter[]> {
  const e = db.prepare("SELECT chapters_url, chapters_json FROM episodes WHERE id = ?").get(id) as
    | { chapters_url: string | null; chapters_json: string | null } | undefined;
  if (!e?.chapters_url) return [];
  if (e.chapters_json) {
    try {
      return parseChapters(e.chapters_json);
    } catch {
      /* se vuelve a descargar */
    }
  }
  const text = await fetchText(e.chapters_url, 20_000);
  const list = parseChapters(text);
  db.prepare("UPDATE episodes SET chapters_json = ? WHERE id = ?").run(text, id);
  return list;
}

// ---------- Listas ----------
export function lists() {
  const ls = db.prepare("SELECT id, name FROM lists ORDER BY name COLLATE NOCASE").all() as { id: number; name: string }[];
  const members = db.prepare("SELECT list_id, podcast_id FROM list_podcasts").all() as { list_id: number; podcast_id: number }[];
  return ls.map((l) => ({ ...l, podcasts: members.filter((m) => m.list_id === l.id).map((m) => m.podcast_id) }));
}

export function createList(name: string): number {
  return Number(db.prepare("INSERT INTO lists (name) VALUES (?)").run(name.trim()).lastInsertRowid);
}
export function renameList(id: number, name: string): void {
  db.prepare("UPDATE lists SET name = ? WHERE id = ?").run(name.trim(), id);
}
export function deleteList(id: number): void {
  db.prepare("DELETE FROM lists WHERE id = ?").run(id);
}
export function setListPodcasts(id: number, podcastIds: number[]): void {
  tx(() => {
    db.prepare("DELETE FROM list_podcasts WHERE list_id = ?").run(id);
    const ins = db.prepare("INSERT OR IGNORE INTO list_podcasts (list_id, podcast_id) SELECT ?, id FROM podcasts WHERE id = ?");
    for (const p of podcastIds) ins.run(id, p);
  });
}
export function setPodcastLists(podcastId: number, listIds: number[]): void {
  tx(() => {
    db.prepare("DELETE FROM list_podcasts WHERE podcast_id = ?").run(podcastId);
    const ins = db.prepare("INSERT OR IGNORE INTO list_podcasts (list_id, podcast_id) SELECT id, ? FROM lists WHERE id = ?");
    for (const l of listIds) ins.run(podcastId, l);
  });
}
export function addToList(listId: number, podcastIds: number[]): void {
  const ins = db.prepare("INSERT OR IGNORE INTO list_podcasts (list_id, podcast_id) VALUES (?, ?)");
  tx(() => podcastIds.forEach((p) => ins.run(listId, p)));
}
