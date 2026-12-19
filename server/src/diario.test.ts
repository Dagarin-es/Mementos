// Diario de series y películas: TMDB (respuestas simuladas), notas enteras, progreso por capítulo y copia.
import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "mementos-test-"));
await import("./db.js");
const d = await import("./diario.js");
const store = await import("./store.js");

test("la clave de TMDB se guarda cifrada y se puede borrar", () => {
  assert.equal(d.tieneClave(), false);
  d.guardarClave("  abc123  ");
  assert.equal(d.clave(), "abc123");
  d.guardarClave("");
  assert.equal(d.tieneClave(), false);
});

test("petición TMDB: clave corta en la dirección, token largo en cabecera, siempre en español", () => {
  const a = d.peticion("/search/tv", { query: "x" }, "0123456789abcdef0123456789abcdef");
  assert.match(a.url, /api_key=0123456789abcdef0123456789abcdef/);
  assert.match(a.url, /language=es-ES/);
  assert.equal(a.headers.Authorization, undefined);
  const b = d.peticion("/search/tv", {}, "e".repeat(60));
  assert.doesNotMatch(b.url, /api_key/);
  assert.equal(b.headers.Authorization, "Bearer " + "e".repeat(60));
});

test("resultados de TMDB: título, año y carátula de series y películas", () => {
  const tv = d.resultados({ results: [{ id: 1, name: "Los Serrano", first_air_date: "2003-04-23", poster_path: "/a.jpg", overview: "Familia" }, { id: 0, name: "x" }] }, "tv");
  assert.equal(tv.length, 1);
  assert.deepEqual([tv[0].titulo, tv[0].anio, tv[0].poster], ["Los Serrano", 2003, "https://image.tmdb.org/t/p/w342/a.jpg"]);
  const m = d.resultados({ results: [{ id: 5, title: "El orfanato", release_date: "2007-10-11", poster_path: null }] }, "movie");
  assert.deepEqual([m[0].titulo, m[0].anio, m[0].poster], ["El orfanato", 2007, null]);
});

test("diario: nota entera de 1 a 10, sin repetir TMDB y con título propio", () => {
  const a = d.crear({ tipo: "movie", tmdb_id: 5, titulo: "El orfanato", anio: 2007 });
  assert.equal(d.crear({ tipo: "movie", tmdb_id: 5, titulo: "otra" }).id, a.id);
  assert.equal(d.cambiar(a.id, { nota: 9, estado: "visto", comentario: "Muy buena" }).nota, 9);
  assert.throws(() => d.cambiar(a.id, { nota: 7.5 }), /sin medias/);
  assert.throws(() => d.cambiar(a.id, { nota: 11 }), /sin medias/);
  assert.ok(d.uno(a.id)!.visto_en > 0);
  const manual = d.crear({ tipo: "movie", titulo: "Película casera", anio: 2001 });
  assert.equal(manual.tmdb_id, 0);
  assert.equal(d.lista("movie").length, 2);
  assert.throws(() => d.crear({ tipo: "xx", titulo: "a" }), /tipo/);
});

test("serie: capítulos vistos → viendo; todos → vista", () => {
  const s = d.crear({ tipo: "tv", tmdb_id: 9, titulo: "Serie", total_eps: 3 });
  assert.equal(d.cambiar(s.id, { eps: ["1x1"] }).estado, "viendo");
  const fin = d.cambiar(s.id, { eps: ["1x1", "1x2", "1x3"] });
  assert.equal(fin.estado, "visto");
  assert.ok(fin.visto_en > 0);
});

test("la copia de seguridad lleva el diario y al importarla no duplica", async () => {
  const copia = store.exportBackup();
  assert.ok(copia.diario.length >= 3);
  const antes = d.lista().length;
  await store.importBackup(JSON.parse(JSON.stringify(copia)));
  assert.equal(d.lista().length, antes);
  d.borrar(d.lista("tv")[0].id);
  await store.importBackup(JSON.parse(JSON.stringify(copia)));
  assert.equal(d.lista().length, antes);
});

test("corazón, estreno y fecha por capítulo; al completar la serie la fecha es la del último capítulo", () => {
  const s = d.crear({ tipo: "tv", tmdb_id: 77, titulo: "Con fechas", total_eps: 2, estreno: "2020-01-02" });
  assert.equal(s.liked, false);
  assert.equal(d.cambiar(s.id, { liked: true }).liked, true);
  const a = d.cambiar(s.id, { eps: ["1x1"], eps_fechas: { "1x1": 1000, "9x9": 5 } });
  assert.deepEqual(a.eps_fechas, { "1x1": 1000 });
  assert.equal(a.estado, "viendo");
  const fin = d.cambiar(s.id, { eps: ["1x1", "1x2"], eps_fechas: { "1x1": 1000, "1x2": 3000 } });
  assert.equal(fin.estado, "visto");
  assert.equal(fin.visto_en, 3000);
  const menos = d.cambiar(s.id, { eps: ["1x1"], eps_fechas: { "1x1": 1000 } });
  assert.equal(menos.estado, "viendo");
  assert.equal(menos.visto_en, 0);
  const peli = d.crear({ tipo: "movie", tmdb_id: 78, titulo: "Peli" });
  const v = d.cambiar(peli.id, { estado: "visto", visto_en: 5000 });
  assert.equal(v.visto_en, 5000);
  assert.equal(d.cambiar(peli.id, { estado: "viendo" }).visto_en, 0);
});
