import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "sync-"));
const S = await import("./sync.js");
const { db } = await import("./db.js");
const store = await import("./store.js");

const e = (o: Partial<import("./sync.js").Estado>) => ({ ...S.vacio(), ...o });
const F = "https://ejemplo/feed";
const pod = { feed: F, inNews: true };

test("primera vez: se une todo y, si chocan, manda la app", () => {
  const r = S.fusionar(null,
    e({ podcasts: [pod], episodios: [{ feed: F, guid: "1", pos: 5000, cambiado: 1 }, { feed: F, guid: "2", played: true }] }),
    e({ podcasts: [pod, { feed: "otro" }], episodios: [{ feed: F, guid: "1", pos: 9000, liked: true, cambiado: 99 }, { feed: F, guid: "3", played: true }] }));
  assert.equal(r.podcasts.length, 2);
  const uno = r.episodios.find((x) => x.guid === "1")!;
  assert.equal(uno.pos, 5000);
  assert.equal(uno.liked, true);
  assert.equal(r.episodios.length, 3);
});

test("después: se copia lo que cambió en un lado, borrados incluidos", () => {
  const base = e({ podcasts: [pod, { feed: "b" }], listas: [{ nombre: "Coche", feeds: [F] }], episodios: [{ feed: F, guid: "1", played: true, liked: true }] });
  const app = e({ podcasts: [pod], listas: [{ nombre: "Coche", feeds: [F] }], episodios: [{ feed: F, guid: "1", played: true }] });
  const srv = e({ ...base, listas: [] });
  const r = S.fusionar(base, app, srv);
  assert.deepEqual(r.podcasts.map((p) => p.feed), [F]);
  assert.equal(r.listas.length, 0);
  assert.equal(r.episodios[0].liked, false);
  assert.equal(r.episodios[0].played, true);
});

test("cambiado en los dos: gana el más reciente", () => {
  const base = e({ podcasts: [pod], episodios: [{ feed: F, guid: "1", pos: 100 }] });
  const r = S.fusionar(base,
    e({ podcasts: [pod], episodios: [{ feed: F, guid: "1", pos: 200, cambiado: 10 }] }),
    e({ podcasts: [pod], episodios: [{ feed: F, guid: "1", pos: 300, cambiado: 20 }] }));
  assert.equal(r.episodios[0].pos, 300);
});

test("diario: capítulos de los dos lados y fechas que no se pierden", () => {
  const serie = { tipo: "tv", tmdbId: 5, titulo: "Silo", estado: "viendo", eps: ["1x1"], epsFechas: { "1x1": 100 } };
  const r = S.fusionar(e({ diario: [serie] }),
    e({ diario: [{ ...serie, eps: ["1x1", "1x2"], epsFechas: { "1x1": 100, "1x2": 200 } }] }),
    e({ diario: [{ ...serie, eps: ["1x1", "1x3"], epsFechas: { "1x1": 100, "1x3": 300 }, nota: 9 }] }));
  assert.deepEqual(r.diario[0].eps, ["1x1", "1x2", "1x3"]);
  assert.deepEqual(r.diario[0].epsFechas, { "1x1": 100, "1x2": 200, "1x3": 300 });
  assert.equal(r.diario[0].nota, 9);
});

test("diario: borrar se propaga, salvo que en el otro lado se haya tocado", () => {
  const peli = { tipo: "movie", tmdbId: 7, titulo: "X", estado: "pendiente" };
  assert.equal(S.fusionar(e({ diario: [peli] }), e({}), e({ diario: [peli] })).diario.length, 0);
  assert.equal(S.fusionar(e({ diario: [peli] }), e({}), e({ diario: [{ ...peli, estado: "visto" }] })).diario.length, 1);
});

test("tiempo escuchado: se suma lo de cada lado", () => {
  const t = (ms: number) => e({ podcasts: [pod], escucha: [{ feed: F, guid: "1", day: "2026-12-22", ms }] });
  assert.equal(S.fusionar(t(100), t(150), t(130)).escucha[0].ms, 180);
  assert.equal(S.fusionar(null, t(150), t(130)).escucha[0].ms, 150);
});

test("contra la base de datos: ida y vuelta, borrado y repetir sin respuesta", async () => {
  db.prepare("INSERT INTO podcasts (feed_url, title, added_at) VALUES (?, 'P', 0)").run(F);
  db.prepare("INSERT INTO episodes (podcast_id, guid, title, audio_url) VALUES (1, '1', 'uno', 'a')").run();
  const estado = e({ podcasts: [pod], episodios: [{ feed: F, guid: "1", pos: 1234, cambiado: 5 }, { feed: F, guid: "no-está", played: true }],
    diario: [{ tipo: "book", titulo: "Dune", autor: "Herbert", estado: "visto", vistoEn: 10 }], musicaEscuchas: [{ id: "s1", title: "T", at: 1 }], musicaNotas: [{ id: "s1", nota: 8 }] });
  const a = await S.sincronizar({ dispositivo: "movil", estado });
  assert.equal(a.primera, true);
  assert.deepEqual(a.sinAplicar.episodios, [S.claveEp({ feed: F, guid: "no-está" })]);
  assert.equal((db.prepare("SELECT position_ms FROM episodes").get() as { position_ms: number }).position_ms, 1234);
  assert.equal(store.lists().length, 0);
  // Segunda vez sin cambios: nada se duplica ni se pierde
  const b = await S.sincronizar({ dispositivo: "movil", rev: a.rev, estado: a.estado });
  assert.equal(b.primera, false);
  assert.equal(b.estado.diario.length, 1);
  assert.equal((db.prepare("SELECT COUNT(*) AS n FROM music_listens").get() as { n: number }).n, 1);
  // En la web se borra el libro y se quita la nota: la app lo recibe
  db.prepare("DELETE FROM media_items").run();
  db.prepare("DELETE FROM music_ratings").run();
  const c = await S.sincronizar({ dispositivo: "movil", rev: b.rev, estado: b.estado });
  assert.equal(c.estado.diario.length, 0);
  assert.equal(c.estado.musicaNotas.length, 0);
});
