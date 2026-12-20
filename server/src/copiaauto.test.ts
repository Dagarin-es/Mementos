import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import type { AjustesCopia } from "./copiaauto.js";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "mementos-test-"));
const { ultimaProgramada } = await import("./copiaauto.js");

const base: AjustesCopia = { frecuencia: 1, hora: 3, dia: 7, carpeta: "/x", ultima: 0, ultimoError: "" };

test("copia diaria: antes de la hora toca la de ayer; después, la de hoy", () => {
  const antes = ultimaProgramada(base, new Date(2026, 11, 20, 2, 0)); // domingo 20-dic, 02:00
  assert.equal(new Date(antes).getDate(), 19); assert.equal(new Date(antes).getHours(), 3);
  const despues = ultimaProgramada(base, new Date(2026, 11, 20, 4, 0));
  assert.equal(new Date(despues).getDate(), 20);
});

test("copia semanal: usa el día elegido (1 lunes … 7 domingo)", () => {
  const lunes = { ...base, frecuencia: 7, dia: 1 };
  const t = new Date(ultimaProgramada(lunes, new Date(2026, 11, 20, 12, 0))); // domingo → el lunes anterior es el 14
  assert.equal(t.getDate(), 14); assert.equal(t.getDay(), 1); assert.equal(t.getHours(), 3);
  const domingo = { ...base, frecuencia: 7, dia: 7 };
  assert.equal(new Date(ultimaProgramada(domingo, new Date(2026, 11, 20, 2, 0))).getDate(), 13); // aún no ha llegado su hora hoy
  assert.equal(new Date(ultimaProgramada(domingo, new Date(2026, 11, 20, 3, 30))).getDate(), 20);
});
