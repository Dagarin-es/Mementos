import { test } from "node:test";
import assert from "node:assert/strict";
import { saltarA, sinActual } from "../src/cola.ts";

const c = (id: number, played = 0) => ({ id, played });
const ids = (l: { id: number }[]) => l.map((x) => x.id);

test("tocar uno de la cola: suena, ninguno se pierde y el anterior pasa al final", () => {
  const r = saltarA([c(1), c(2), c(3), c(4)], 0, 2);
  assert.deepEqual(ids(r.cola), [3, 2, 4, 1]);
  assert.equal(r.index, 0);
});
test("lo que ya había pasado se queda donde estaba", () => {
  const r = saltarA([c(9, 1), c(1), c(2), c(3)], 1, 3);
  assert.deepEqual(ids(r.cola), [9, 3, 2, 1]);
  assert.equal(r.index, 1);
});
test("lo terminado no vuelve a la cola", () => {
  assert.deepEqual(ids(saltarA([c(1, 1), c(2), c(3)], 0, 2).cola), [3, 2]);
});
test("quitar lo cargado", () => {
  assert.deepEqual(sinActual([c(1), c(2), c(3)], 0), { cola: [c(2), c(3)], index: 0 });
  assert.equal(sinActual([c(1)], 0), null);
});
