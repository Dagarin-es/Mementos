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
