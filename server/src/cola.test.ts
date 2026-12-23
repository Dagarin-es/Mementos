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
