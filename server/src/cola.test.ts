import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "cola-"));
const cola = await import("./cola.js");

const i = (guid: string) => ({ feed: "https://ejemplo/feed", guid });

test("cola: gana el último cambio, y un envío sin cambios no pisa nada", () => {
  assert.deepEqual(cola.poner({ at: 0, items: [] }).items, []);
  assert.equal(cola.poner({ at: 100, items: [i("a"), i("b")] }).items.length, 2);
  assert.deepEqual(cola.poner({ at: 50, items: [i("x")] }).items, [i("a"), i("b")]);
  assert.deepEqual(cola.poner({ at: 100, items: [] }).items, [i("a"), i("b")]);
  assert.deepEqual(cola.poner({ at: 200, items: [i("b")] }).items, [i("b")]);
  assert.deepEqual(cola.poner({ at: 300, items: [] }).items, []); // vaciada a propósito
});

test("cola: un reloj adelantado no gana para siempre", () => {
  const r = cola.poner({ at: Date.now() + 86_400_000, items: [i("a")] });
  assert.ok(r.at <= Date.now() + 60_000);
});

test("cola de música: gana el último cambio y viaja con su ficha y su punto", () => {
  const c = (id: string) => ({ id, titulo: "t" + id, artista: "a", album: "b", albumId: null, pista: 1, anio: 2000, segundos: 180, caratula: null });
  assert.equal(cola.leerMusica().at, 0);
  const r = cola.ponerMusica({ at: 100, canciones: [c("1"), c("2"), { id: 3 }], idx: 1, pos: 4500.4 });
  assert.deepEqual([r.canciones.map((x) => x.id), r.idx, r.pos], [["1", "2"], 1, 4500]);
  assert.equal(cola.ponerMusica({ at: 50, canciones: [c("9")] }).canciones.length, 2);
  assert.equal(cola.ponerMusica({ at: 200, canciones: [], idx: 7 }).idx, 0);
});
