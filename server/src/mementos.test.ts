import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "mementos-m-"));
const { datos, extraDeTmdb } = await import("./mementos.js");

test("sin nada apuntado, los datos salen vacíos", async () => {
  const d = await datos(0, Date.now());
  assert.deepEqual([d.podcasts, d.terminados, d.escucha, d.musica, d.fichas], [[], [], [], [], []]);
});

test("de la ficha de TMDB se saca lo justo", () => {
  const e = extraDeTmdb({ genres: [{ name: "Drama" }], runtime: 120, budget: 5, revenue: 9, original_title: "X", credits: { cast: [{ name: "A" }] } }, "movie");
  assert.deepEqual(e, { generos: ["Drama"], duracion: 120, reparto: ["A"], presupuesto: 5, recaudacion: 9, tituloOriginal: "X" });
  assert.equal(extraDeTmdb({ episode_run_time: [], last_episode_to_air: { runtime: 47 } }, "tv").duracion, 47);
});

test("fichas de páginas y de temas de los podcasts", async () => {
  const { categoriaDeFeed } = await import("./mementos.js");
  assert.equal(categoriaDeFeed('<channel><itunes:category text="Society &amp; Culture"><itunes:category text="History"/></itunes:category><item><itunes:category text="Sports"/>'), "Society & Culture");
  assert.equal(categoriaDeFeed("<channel><item/>"), "");
});

test("las notas del día: en cada día gana lo último escrito, también un borrado", async () => {
  const notas = await import("./notas.js");
  notas.poner("2026-12-20", "Primera", 1000);
  assert.deepEqual(notas.unir({ "2026-12-20": { t: "Vieja", at: 500 }, "2026-12-21": { t: "Otra", at: 2000 }, mal: { t: "x", at: 1 } }),
    { "2026-12-20": { t: "Primera", at: 1000 }, "2026-12-21": { t: "Otra", at: 2000 } });
  notas.unir({ "2026-12-20": { t: "", at: 3000 } });
  assert.deepEqual(notas.textos(), { "2026-12-21": "Otra" });
  assert.deepEqual((await datos(0, Date.now())).notas, { "2026-12-21": "Otra" });
});
