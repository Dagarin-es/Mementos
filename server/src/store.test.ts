// Novedades: lo que llega al actualizar entra; lo del alta, no. Sale al escucharlo, al quitarlo o al marcar todo.
import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "mementos-test-"));
const { db } = await import("./db.js");
const store = await import("./store.js");

const ep = (guid: string, pubDate: number) => ({
  guid, title: guid, description: null, pubDate, audioUrl: `https://ej.es/${guid}.mp3`, imageUrl: null, durationSec: 60, chaptersUrl: null,
});
const feed = (eps: ReturnType<typeof ep>[]) => ({ title: "P", author: null, description: null, imageUrl: null, link: null, episodes: eps }) as never;

test("Novedades y contadores", () => {
  const now = Date.now();
  const id = Number(db.prepare("INSERT INTO podcasts (feed_url, title, added_at) VALUES ('https://ej.es/f', 'P', 0)").run().lastInsertRowid);
  const lista = store.createList("Coche");
  store.addToList(lista, [id]);

  store.savePodcast(id, feed([ep("viejo", now - 86400_000)]));
  assert.equal(store.counters().novedades, 0, "lo que había al suscribirse no es nuevo");

  store.savePodcast(id, feed([ep("viejo", now - 86400_000), ep("a", now), ep("b", now - 1000), ep("antiguo", now - 90 * 86400_000)]), true);
  let c = store.counters();
  assert.equal(c.novedades, 2, "dos nuevos (el de hace 90 días no cuenta)");
  assert.equal(c.listas[lista], 2);
  assert.equal(c.podcasts[id], 2);
  const news = store.news() as { id: number; title: string }[];
  assert.deepEqual(news.map((e) => e.title), ["a", "b"]);
  assert.equal((store.news(lista) as unknown[]).length, 2);

  store.setProgress(news[0].id, 0, true);
  assert.equal(store.counters().novedades, 1, "escuchado: sale de Novedades");
  store.dismissNew(news[1].id);
  assert.equal(store.counters().novedades, 0, "quitado a mano");

  store.savePodcast(id, feed([ep("c", now)]), true);
  assert.equal(store.counters().novedades, 1);
  store.markPodcastPlayed(id);
  assert.equal(store.counters().novedades, 0, "marcar todo como escuchado");

  store.setInNews(id, false);
  store.savePodcast(id, feed([ep("d", now)]), true);
  assert.equal(store.counters().novedades, 0, "podcast fuera de Novedades");
  store.setInNews(id, true);
  store.savePodcast(id, feed([ep("e", now)]), true);
  assert.equal(store.counters().novedades, 1);
  store.setInNews(id, false);
  assert.equal(store.counters().novedades, 0, "al sacarlo, sus nuevos salen");
});

test("Estadísticas: tiempo escuchado y terminados (lo marcado a mano no cuenta)", () => {
  const id = Number(db.prepare("INSERT INTO podcasts (feed_url, title, added_at) VALUES ('https://ej.es/s', 'S', 0)").run().lastInsertRowid);
  store.savePodcast(id, feed([ep("s1", Date.now()), ep("s2", Date.now() - 1000)]));
  const [e1, e2] = (db.prepare("SELECT id FROM episodes WHERE podcast_id = ? ORDER BY guid").all(id) as { id: number }[]).map((r) => r.id);
  store.addListening(e1, 30_000);
  store.addListening(e1, 15_000);
  store.addCompletion(e1);
  store.setProgress(e1, 0, true);
  store.addCompletion(e1); // ya escuchado: no cuenta dos veces
  store.setProgress(e2, 0, true); // marcado a mano: no cuenta
  const s = store.stats();
  assert.equal(s.hoy_ms, 45_000);
  assert.equal(s.total_ms, 45_000);
  assert.equal(s.terminados_total, 1);
  const p = (store.listPodcasts() as { id: number; total: number; sin_escuchar: number }[]).find((x) => x.id === id)!;
  assert.equal(p.total, 2);
  assert.equal(p.sin_escuchar, 0);
});

test("Corazones: marcar, listar y quitar", () => {
  const id = Number(db.prepare("INSERT INTO podcasts (feed_url, title, added_at) VALUES ('https://ej.es/c', 'C', 0)").run().lastInsertRowid);
  store.savePodcast(id, feed([ep("x", 2000), ep("y", 1000)]));
  const eps = store.episodes(id) as { id: number; liked: number }[];
  assert.equal(eps[0].liked, 0);
  assert.equal((store.likedEpisodes() as unknown[]).length, 0);
  store.setLiked(eps[1].id, true);
  store.setLiked(eps[0].id, true);
  assert.deepEqual((store.likedEpisodes() as { id: number }[]).map((e) => e.id), [eps[0].id, eps[1].id], "los más nuevos primero");
  store.setLiked(eps[0].id, false);
  assert.deepEqual((store.likedEpisodes() as { id: number }[]).map((e) => e.id), [eps[1].id]);
});

test("Fecha de escucha: solo al escuchar de verdad, no al marcar a mano", () => {
  const id = Number(db.prepare("INSERT INTO podcasts (feed_url, title, added_at) VALUES ('https://ej.es/g', 'Q', 0)").run().lastInsertRowid);
  store.savePodcast(id, feed([ep("x", 1), ep("y", 2)]));
  const [a, b] = (store.episodes(id) as { id: number }[]).map((e) => e.id);
  const row = (i: number) => db.prepare("SELECT played, listened_at FROM episodes WHERE id = ?").get(i) as { played: number; listened_at: number };
  store.setProgress(a, 0, true, false);
  assert.equal(row(a).played, 1);
  assert.equal(row(a).listened_at, 0, "marcado a mano: sin fecha");
  store.setProgress(b, 0, true, true);
  assert.ok(row(b).listened_at > 0, "escuchado entero: con fecha");
  store.setProgress(b, 0, false);
  assert.equal(row(b).listened_at, 0, "al desmarcarlo se borra la fecha");
});

test("Etiquetas 2.0 guardadas y transcripción borrada al escucharlo", () => {
  const id = Number(db.prepare("INSERT INTO podcasts (feed_url, title, added_at) VALUES ('https://ej.es/h', 'R', 0)").run().lastInsertRowid);
  const e = { ...ep("t", 1), tagsJson: JSON.stringify({ tags: [{ name: "transcript", attrs: { url: "https://ej.es/t.vtt", type: "text/vtt" }, text: "", children: [] }], info: {} }) };
  store.savePodcast(id, feed([e as never]));
  const eid = (store.episodes(id) as { id: number; has_transcript: number }[])[0];
  assert.equal(eid.has_transcript, 1, "el episodio dice que tiene transcripción");
  db.prepare("UPDATE episodes SET transcript_json = '[{\"startMs\":0,\"speaker\":null,\"text\":\"hola\"}]' WHERE id = ?").run(eid.id);
  store.setProgress(eid.id, 0, true, true);
  const r = db.prepare("SELECT transcript_json FROM episodes WHERE id = ?").get(eid.id) as { transcript_json: string | null };
  assert.equal(r.transcript_json, null, "la transcripción se borra al escucharlo");
});

test("Copia de seguridad: exporta lo escuchado y los corazones", () => {
  const b = store.exportBackup() as { mementos: number; podcasts: unknown[]; episodios: { liked: boolean }[] };
  assert.equal(b.mementos, 1);
  assert.ok(b.podcasts.length >= 2);
  assert.ok(Array.isArray(b.episodios));
});

test("importar copia con listas no falla por transacciones anidadas", async () => {
  const id = Number(db.prepare("INSERT INTO podcasts (feed_url, title, added_at) VALUES ('https://ej.es/copia', 'C', 0)").run().lastInsertRowid);
  const e = Number(db.prepare("INSERT INTO episodes (podcast_id, guid, title, audio_url, pub_date) VALUES (?, 'g1', 'g1', 'https://ej.es/g1.mp3', 1)").run(id).lastInsertRowid);
  // Mismo flujo que importBackup (listas dentro de tx): antes lanzaba «cannot start a transaction within a transaction»
  const { tx } = await import("./db.js");
  tx(() => {
    const l = store.createList("Anidada");
    store.addToList(l, [id]);
    db.prepare("UPDATE episodes SET position_ms = 5 WHERE id = ?").run(e);
  });
  assert.equal((db.prepare("SELECT position_ms p FROM episodes WHERE id = ?").get(e) as { p: number }).p, 5);
  assert.throws(() => tx(() => { tx(() => { throw new Error("x"); }); }), /x/);
  tx(() => 1); // y la profundidad vuelve a cero tras un error
});

test("Seguir escuchando: quitar conserva la posición y vuelve al reproducir", () => {
  const pid = Number(db.prepare("INSERT INTO podcasts (feed_url, title, added_at) VALUES ('https://ej.es/cont', 'K', 0)").run().lastInsertRowid);
  const e = Number(db.prepare("INSERT INTO episodes (podcast_id, guid, title, audio_url, pub_date) VALUES (?, 'k1', 'k1', 'https://ej.es/k1.mp3', 1)").run(pid).lastInsertRowid);
  store.setProgress(e, 5000);
  const esta = () => (store.inProgress() as { id: number }[]).some((x) => x.id === e);
  assert.ok(esta());
  store.ocultarDeContinuar(e);
  assert.ok(!esta());
  assert.equal((db.prepare("SELECT position_ms p, played pl FROM episodes WHERE id = ?").get(e) as { p: number; pl: number }).p, 5000);
  store.setProgress(e, 6000);
  assert.ok(esta(), "al volver a reproducir sale otra vez");
});

test("valoración de episodios: media del podcast, validación y copia de seguridad", () => {
  const id = Number(db.prepare("INSERT INTO podcasts (feed_url, title, added_at) VALUES ('https://ej.es/nota', 'N', 0)").run().lastInsertRowid);
  store.savePodcast(id, feed([ep("n1", 1000), ep("n2", 2000), ep("n3", 3000)]));
  const ids = (db.prepare("SELECT id FROM episodes WHERE podcast_id = ? ORDER BY pub_date").all(id) as { id: number }[]).map((r) => r.id);
  store.setRating(ids[0], 8);
  store.setRating(ids[1], 7);
  const p = store.listPodcasts().find((x) => (x as { id: number }).id === id) as unknown as { nota_media: number; valorados: number };
  assert.equal(p.valorados, 2);
  assert.equal(p.nota_media, 7.5, "la media sale de las notas de sus episodios (el que no tiene nota no cuenta)");
  assert.equal((store.episodes(id) as { rating: number }[]).find((e) => e.rating === 7) !== undefined, true);
  assert.throws(() => store.setRating(ids[2], 7.5), /sin medias/);
  assert.throws(() => store.setRating(ids[2], 11), /sin medias/);
  const copia = store.exportBackup() as { episodios: { guid: string; nota: number }[] };
  assert.deepEqual(copia.episodios.filter((e) => e.nota > 0).map((e) => [e.guid, e.nota]).sort(), [["n1", 8], ["n2", 7]]);
  store.setRating(ids[0], 0);
  assert.equal(store.listPodcasts().length > 0, true);
});
