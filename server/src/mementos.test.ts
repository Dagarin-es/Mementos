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
