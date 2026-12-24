import { test } from "node:test";
import assert from "node:assert/strict";
import { alPulso, guion, mejorInicio, ritmo } from "../src/mementos/ritmo.ts";

const HZ = 22050;
/** Golpes secos cada `periodo` segundos, el primero en `desde`; más fuertes a partir de `fuerteDesde`. */
function pista(seg: number, periodo: number, desde: number, fuerteDesde = 0) {
  const m = new Float32Array(Math.round(seg * HZ));
  for (let t = desde; t < seg; t += periodo) {
    const i0 = Math.round(t * HZ), v = t >= fuerteDesde ? 0.9 : 0.15;
    for (let i = 0; i < 1500 && i0 + i < m.length; i++) m[i0 + i] = v * Math.sin(i / 3) * (1 - i / 1500);
  }
  return m;
}
const resto = (x: number, p: number) => { const r = ((x % p) + p) % p; return Math.min(r, p - r); };

test("encuentra el pulso y dónde cae", () => {
  for (const periodo of [0.5, 0.625, 0.4]) {
    const r = ritmo(pista(30, periodo, 0.2), HZ);
    assert.ok(Math.abs(r.periodo - periodo) < 0.006, `periodo ${r.periodo} != ${periodo}`);
    assert.ok(resto(r.primero - 0.2, periodo) < 0.05, `primero ${r.primero}`);
  }
});
test("sin ritmo, un compás tranquilo", () => {
  assert.deepEqual(ritmo(new Float32Array(HZ * 30), HZ), { periodo: 0.6, primero: 0 });
});
test("elige el trozo más animado y cae en un pulso", () => {
  const m = pista(90, 0.5, 0, 45);
  const r = ritmo(m, HZ);
  const ini = mejorInicio(m, HZ, 20, r);
  assert.ok(ini >= 43 && ini <= 70, `inicio ${ini}`);
  assert.ok(resto(ini - r.primero, r.periodo) < 0.001);
  assert.equal(mejorInicio(pista(10, 0.5, 0), HZ, 20, r), 0);
  assert.ok(alPulso(100, r, 30) <= 30);
});
test("el guion va a compás y sin huecos; las fichas largas duran más", () => {
  const g = guion(0.5, [0.6, 2.5]);
  assert.equal(g.fichas[0].desde, g.entrada.dura);
  assert.ok(g.fichas[1].dura > g.fichas[0].dura);
  for (const t of [g.entrada, ...g.fichas]) assert.ok(resto(t.dura, 0.5) < 1e-9);
  assert.equal(g.total, g.entrada.dura + g.fichas[0].dura + g.fichas[1].dura + g.cierre.dura);
});
