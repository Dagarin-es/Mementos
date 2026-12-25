// Repositorio: podcasts, episodios, listas. Todo pasa por aquí (igual que Repository.kt en la app).
import * as notasDia from "./notas.js";
import * as diario from "./diario.js";
import { db, tx } from "./db.js";
import { parseFeed, parseChapters, type Chapter, type ParsedFeed } from "./feed.js";
import { fetchText } from "./net.js";
import { parseTranscript, rankTranscripts, type TranscriptLine, type TranscriptSrc } from "./transcript.js";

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
  e.chapters_url IS NOT NULL AS has_chapters, e.position_ms, e.played, e.liked, e.rating, e.listened_at, e.updated_at,
  (e.transcript_json IS NOT NULL OR e.tags_json LIKE '%"name":"transcript"%') AS has_transcript, (${NEW_EP}) AS is_new`;

/** markNew: los episodios que entren ahora van a Novedades (no al suscribirse: el archivo antiguo no es nuevo). */
export function savePodcast(id: number, f: ParsedFeed, markNew = false): void {
  const now = Date.now();
  const p = getPodcast(id);
  const nuevo = (pub: number) => (markNew && p?.in_news && (!pub || pub > now - NEW_MAX_AGE) ? 1 : 0);
  tx(() => {
    db.prepare(
      "UPDATE podcasts SET title=?, author=?, description=?, image_url=?, link=?, tags_json=?, refreshed_at=?, last_error=NULL WHERE id=?",
    ).run(f.title, f.author, f.description, f.imageUrl, f.link, f.tagsJson ?? null, now, id);
    const up = db.prepare(`INSERT INTO episodes (podcast_id, guid, title, description, pub_date, audio_url, image_url, duration_sec, chapters_url, updated_at, is_new, tags_json)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT (podcast_id, guid) DO UPDATE SET title=excluded.title, description=excluded.description,
        pub_date=excluded.pub_date, audio_url=excluded.audio_url, image_url=excluded.image_url,
        duration_sec=excluded.duration_sec, tags_json=excluded.tags_json,
        chapters_json = CASE WHEN episodes.chapters_url IS excluded.chapters_url THEN episodes.chapters_json ELSE NULL END,
        chapters_url=excluded.chapters_url`);
    for (const e of f.episodes) {
      up.run(id, e.guid, e.title, e.description, e.pubDate, e.audioUrl, e.imageUrl, e.durationSec, e.chaptersUrl, now, nuevo(e.pubDate), e.tagsJson ?? null);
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
      (SELECT MAX(pub_date) FROM episodes e WHERE e.podcast_id = p.id) AS latest,
      (SELECT AVG(rating) FROM episodes e WHERE e.podcast_id = p.id AND e.rating > 0) AS nota_media,
      (SELECT COUNT(*) FROM episodes e WHERE e.podcast_id = p.id AND e.rating > 0) AS valorados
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
  db.prepare("UPDATE episodes SET liked = ?, updated_at = ? WHERE id = ?").run(liked ? 1 : 0, Date.now(), id);
}

/** Valida una nota: 0 (quitarla) o un entero de 1 a 10. */
export function notaValida(n: unknown): number {
  const v = Number(n);
  if (!Number.isInteger(v) || v < 0 || v > 10) throw new Error("La nota va de 1 a 10 estrellas, sin medias");
  return v;
}
/** Nota media de un podcast (de sus episodios valorados) y cuántos son. */
export function notaMedia(podcastId: number): { nota_media: number | null; valorados: number } {
  return db.prepare("SELECT AVG(rating) AS nota_media, COUNT(*) AS valorados FROM episodes WHERE podcast_id = ? AND rating > 0").get(podcastId) as { nota_media: number | null; valorados: number };
}
/** Pone (o quita, con 0) la nota de un episodio. */
export function setRating(id: number, nota: number): void {
  db.prepare("UPDATE episodes SET rating = ?, updated_at = ? WHERE id = ?").run(notaValida(nota), Date.now(), id);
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
    WHERE e.position_ms > 0 AND e.played = 0 AND e.cont_oculto = 0 ORDER BY e.updated_at DESC LIMIT 12`).all();
}

/** Quita un episodio de «Seguir escuchando» (o lo devuelve): la posición y lo pendiente se quedan como estaban. */
export function ocultarDeContinuar(id: number, oculto = true): void {
  db.prepare("UPDATE episodes SET cont_oculto = ? WHERE id = ?").run(oculto ? 1 : 0, id);
}

/**
 * Guarda la posición y, si se indica, el estado de escuchado. `natural`: llegó al final escuchándolo (guarda la fecha de
 * escucha); marcarlo a mano no la guarda. Al quedar escuchado se borra la transcripción guardada.
 */
export function setProgress(id: number, positionMs: number, played?: boolean, natural = false): void {
  if (played === undefined) {
    db.prepare("UPDATE episodes SET position_ms = ?, updated_at = ?, cont_oculto = 0 WHERE id = ?").run(Math.max(0, Math.round(positionMs)), Date.now(), id);
  } else {
    // Escuchado (o desmarcado a mano): en ambos casos deja de estar en Novedades
    db.prepare(`UPDATE episodes SET position_ms = ?, played = ?, is_new = 0, updated_at = ?,
        listened_at = CASE WHEN ? = 0 THEN 0 WHEN ? = 1 THEN ? ELSE listened_at END,
        transcript_json = CASE WHEN ? = 1 THEN NULL ELSE transcript_json END WHERE id = ?`)
      .run(Math.max(0, Math.round(positionMs)), played ? 1 : 0, Date.now(), played ? 1 : 0, natural ? 1 : 0, Date.now(), played ? 1 : 0, id);
  }
}

// ---------- Información (Tags 2.0) y transcripción ----------
export function info(id: number) {
  const e = db.prepare(`SELECT e.id, e.podcast_id, e.title, e.description, e.pub_date, e.duration_sec, e.listened_at, e.played, e.tags_json, e.rating,
      p.title AS podcast_title, p.author AS podcast_author, p.description AS podcast_description, p.feed_url, p.tags_json AS podcast_tags
    FROM episodes e JOIN podcasts p ON p.id = e.podcast_id WHERE e.id = ?`).get(id) as Record<string, unknown> | undefined;
  return e;
}
export function podcastInfo(id: number) {
  return db.prepare("SELECT id, title, author, description, feed_url, link, tags_json FROM podcasts WHERE id = ?").get(id);
}

/** La transcripción del episodio: la guardada o, si no, se descarga del feed y se guarda. */
export async function transcript(id: number): Promise<TranscriptLine[] | null> {
  const e = db.prepare("SELECT tags_json, transcript_json FROM episodes WHERE id = ?").get(id) as
    | { tags_json: string | null; transcript_json: string | null } | undefined;
  if (!e) return null;
  if (e.transcript_json) {
    try { return JSON.parse(e.transcript_json) as TranscriptLine[]; } catch { /* se vuelve a descargar */ }
  }
  let srcs: TranscriptSrc[] = [];
  try {
    const tags = (JSON.parse(e.tags_json ?? "{}") as { tags?: { name: string; attrs: Record<string, string> }[] }).tags ?? [];
    srcs = tags.filter((t) => t.name.toLowerCase() === "transcript" && t.attrs.url)
      .map((t) => ({ url: t.attrs.url, type: t.attrs.type ?? "", language: t.attrs.language ?? null }));
  } catch { /* sin etiquetas */ }
  for (const s of rankTranscripts(srcs)) {
    try {
      const lines = parseTranscript(await fetchText(s.url, 20_000), s.type);
      if (lines.length) {
        db.prepare("UPDATE episodes SET transcript_json = ? WHERE id = ?").run(JSON.stringify(lines), id);
        return lines;
      }
    } catch { /* prueba la siguiente */ }
  }
  return null;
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
  // 0.19: episodios sin escuchar (todos, no solo los nuevos): total y por lista
  const sinTotal = (db.prepare("SELECT COUNT(*) AS n FROM episodes e WHERE e.played = 0").get() as { n: number }).n;
  const sinLista = db.prepare(`SELECT lp.list_id AS id, COUNT(*) AS n FROM episodes e
    JOIN list_podcasts lp ON lp.podcast_id = e.podcast_id WHERE e.played = 0 GROUP BY lp.list_id`).all() as { id: number; n: number }[];
  return {
    novedades: total,
    listas: Object.fromEntries(byList.map((r) => [r.id, r.n])),
    podcasts: Object.fromEntries(byPodcast.map((r) => [r.id, r.n])),
    sinEscuchar: sinTotal,
    sinEscucharListas: Object.fromEntries(sinLista.map((r) => [r.id, r.n])),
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
  db.prepare("UPDATE episodes SET played = 1, is_new = 0, position_ms = 0, transcript_json = NULL, updated_at = ? WHERE podcast_id = ? AND (played = 0 OR is_new = 1)")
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

// ---------- Copia de seguridad (mismo formato que la de la app) ----------
export function exportBackup() {
  const pods = db.prepare("SELECT id, feed_url, title, in_news FROM podcasts").all() as { id: number; feed_url: string; title: string; in_news: number }[];
  const feedOf = new Map(pods.map((p) => [p.id, p.feed_url]));
  const eps = db.prepare("SELECT id, podcast_id, guid FROM episodes").all() as { id: number; podcast_id: number; guid: string }[];
  const key = new Map(eps.map((e) => [e.id, { feed: feedOf.get(e.podcast_id) ?? "", guid: e.guid }]));
  const lists = lists_();
  return {
    mementos: 1,
    fecha: Date.now(),
    podcasts: pods.map((p) => ({ feed: p.feed_url, title: p.title, inNews: !!p.in_news })),
    listas: lists.map((l) => ({ nombre: l.name, feeds: l.podcasts.map((id) => feedOf.get(id)).filter(Boolean) })),
    episodios: (db.prepare(
      "SELECT id, position_ms, played, liked, is_new, listened_at, rating FROM episodes WHERE position_ms > 0 OR played = 1 OR liked = 1 OR is_new = 1 OR rating > 0",
    ).all() as Record<string, number>[]).map((e) => ({
      ...key.get(e.id), pos: e.position_ms, played: !!e.played, liked: !!e.liked, isNew: !!e.is_new, listenedAt: e.listened_at, nota: e.rating,
    })),
    escucha: (db.prepare("SELECT day, episode_id, ms FROM listen_time").all() as { day: string; episode_id: number; ms: number }[])
      .filter((t) => key.has(t.episode_id)).map((t) => ({ ...key.get(t.episode_id), day: t.day, ms: t.ms })),
    terminados: (db.prepare("SELECT episode_id, at FROM completions").all() as { episode_id: number; at: number }[])
      .filter((t) => key.has(t.episode_id)).map((t) => ({ ...key.get(t.episode_id), at: t.at })),
    // Diario de series y películas (0.17)
    diario: (db.prepare("SELECT * FROM media_items ORDER BY id").all() as Record<string, unknown>[]).map((m) => ({
      tipo: m.tipo, tmdbId: m.tmdb_id, titulo: m.titulo, anio: m.anio, poster: m.poster, sinopsis: m.sinopsis, estado: m.estado, nota: m.nota,
      comentario: m.comentario, vistoEn: m.visto_en, eps: JSON.parse(String(m.eps)), totalEps: m.total_eps,
      liked: !!m.liked, estreno: m.estreno, epsFechas: JSON.parse(String(m.eps_fechas ?? "{}")), revistas: JSON.parse(String(m.revistas ?? "[]")),
      autor: m.autor ?? "", extId: m.ext_id ?? "",
    })),
    // 0.19: cada escucha de música con su fecha
    musicaEscuchas: db.prepare("SELECT song_id AS id, title, artist, album, at, ms FROM music_listens ORDER BY at").all(),
    // 0.36: la nota escrita de cada día
    notas: notasDia.todas(),
  };
}
const lists_ = lists;

/** Aplica una copia: sigue los podcasts que falten (con red) y deja cada episodio como estaba. */
export async function importBackup(b: ReturnType<typeof exportBackup> | Record<string, unknown>) {
  const o = b as Record<string, unknown[]> & { mementos?: number };
  if (!o || !o.mementos) throw new Error("No parece una copia de Mementos");
  const ids = new Map<string, number>();
  const failed: string[] = [];
  for (const p of (o.podcasts ?? []) as { feed: string; title?: string; inNews?: boolean }[]) {
    try {
      const row = await addPodcast(p.feed);
      ids.set(p.feed, row.id);
      db.prepare("UPDATE podcasts SET in_news = ? WHERE id = ?").run(p.inNews === false ? 0 : 1, row.id);
    } catch {
      failed.push(p.title ?? p.feed);
    }
  }
  const epId = (k: { feed: string; guid: string }) => {
    const pid = ids.get(k.feed);
    if (!pid) return undefined;
    return (db.prepare("SELECT id FROM episodes WHERE podcast_id = ? AND guid = ?").get(pid, k.guid) as { id: number } | undefined)?.id;
  };
  let restored = 0;
  tx(() => {
    const existing = lists();
    for (const l of (o.listas ?? []) as { nombre: string; feeds: string[] }[]) {
      const id = existing.find((x) => x.name === l.nombre)?.id ?? createList(l.nombre);
      addToList(id, l.feeds.map((f) => ids.get(f)).filter((x): x is number => !!x));
    }
    for (const e of (o.episodios ?? []) as { feed: string; guid: string; pos: number; played: boolean; liked: boolean; isNew: boolean; listenedAt: number; nota?: number }[]) {
      const id = epId(e);
      if (!id) continue;
      db.prepare("UPDATE episodes SET position_ms=?, played=?, liked=?, is_new=?, listened_at=?, rating=? WHERE id=?")
        .run(e.pos ?? 0, e.played ? 1 : 0, e.liked ? 1 : 0, e.isNew ? 1 : 0, e.listenedAt ?? 0, Number.isInteger(e.nota) && e.nota! >= 0 && e.nota! <= 10 ? e.nota! : 0, id);
      restored++;
    }
    for (const m of (o.diario ?? []) as Record<string, any>[]) {
      if (m.tipo === "book") { try { diario.crear({ tipo: "book", titulo: m.titulo, anio: m.anio, poster: m.poster, sinopsis: m.sinopsis, estado: m.estado, nota: m.nota,
          comentario: m.comentario, visto_en: m.vistoEn ?? 0, liked: m.liked, autor: m.autor, ext_id: m.extId, revistas: m.revistas }); } catch { /* ficha rara */ } continue; }
      const ya = m.tmdbId > 0
        ? db.prepare("SELECT id FROM media_items WHERE tipo = ? AND tmdb_id = ?").get(m.tipo, m.tmdbId)
        : db.prepare("SELECT id FROM media_items WHERE tipo = ? AND tmdb_id = 0 AND titulo = ? AND anio = ?").get(m.tipo, m.titulo, m.anio ?? 0);
      if (ya) continue;
      try {
        diario.crear({ tipo: m.tipo, tmdb_id: m.tmdbId, titulo: m.titulo, anio: m.anio, poster: m.poster, sinopsis: m.sinopsis, estado: m.estado, nota: m.nota,
          comentario: m.comentario, visto_en: m.vistoEn, eps: m.eps, total_eps: m.totalEps,
          liked: m.liked, estreno: m.estreno, eps_fechas: m.epsFechas, revistas: m.revistas });
      } catch { /* una ficha rara no impide importar el resto */ }
    }
    for (const m of (o.musicaEscuchas ?? []) as { id: string; title: string; artist: string; album: string; at: number; ms?: number }[]) {
      if (!m?.id || !Number.isFinite(m.at)) continue;
      const ya = db.prepare("SELECT 1 FROM music_listens WHERE song_id = ? AND at = ?").get(m.id, m.at);
      if (!ya) db.prepare("INSERT INTO music_listens (song_id, title, artist, album, at, ms) VALUES (?, ?, ?, ?, ?, ?)").run(m.id, String(m.title ?? ""), String(m.artist ?? ""), String(m.album ?? ""), m.at, Number(m.ms) || 0);
    }
    for (const t of (o.escucha ?? []) as { feed: string; guid: string; day: string; ms: number }[]) {
      const id = epId(t);
      if (id) db.prepare(`INSERT INTO listen_time (day, episode_id, podcast_id, ms) SELECT ?, ?, podcast_id, ? FROM episodes WHERE id = ?
        ON CONFLICT (day, episode_id) DO UPDATE SET ms = MAX(ms, excluded.ms)`).run(t.day, id, t.ms, id);
    }
    for (const t of (o.terminados ?? []) as { feed: string; guid: string; at: number }[]) {
      const id = epId(t);
      if (id && !db.prepare("SELECT 1 FROM completions WHERE episode_id = ? AND at = ?").get(id, t.at)) {
        db.prepare("INSERT INTO completions (episode_id, podcast_id, at) SELECT id, podcast_id, ? FROM episodes WHERE id = ?").run(t.at, id);
      }
    }
  });
  notasDia.unir(o.notas);
  return { podcasts: ids.size, episodios: restored, fallidos: failed };
}
