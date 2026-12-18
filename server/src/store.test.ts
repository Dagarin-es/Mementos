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
