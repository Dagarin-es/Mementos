import test from "node:test";
import assert from "node:assert/strict";
import { letraDeLrclib, letraDeSubsonic, letraPlana, parseLrc } from "./letras.js";

test("LRC: varias marcas por línea, fracciones y offset", () => {
  const l = parseLrc("[ar:Alguien]\n[offset:+500]\n[00:01.50] Hola\n[00:10.00][00:20.5]Estribillo\n\n[01:02:03]Final");
  assert.deepEqual(l.map((x) => [x.startMs, x.text]), [[1000, "Hola"], [9500, "Estribillo"], [20000, "Estribillo"], [61530, "Final"]]);
});

test("letra plana y letra de OpenSubsonic", () => {
  assert.deepEqual(letraPlana("a\n\n\nb\n").map((x) => x.text), ["a", "", "b"]);
  const l = letraDeSubsonic({ lyricsList: { structuredLyrics: [
    { synced: false, line: [{ value: "sin tiempos" }] },
    { synced: true, offset: 100, line: [{ start: 1000, value: "uno" }, { start: 2500, value: "dos" }] },
  ] } })!;
  assert.equal(l.sincronizada, true);
  assert.deepEqual(l.lineas, [{ startMs: 1100, text: "uno" }, { startMs: 2600, text: "dos" }]);
  assert.equal(letraDeSubsonic({ lyricsList: {} }), null);
});

test("letra de LRCLIB: prefiere la sincronizada", () => {
  assert.equal(letraDeLrclib({ syncedLyrics: "[00:01.00]hola", plainLyrics: "hola" })!.sincronizada, true);
  assert.equal(letraDeLrclib({ syncedLyrics: null, plainLyrics: "hola\nadiós" })!.sincronizada, false);
  assert.equal(letraDeLrclib({ syncedLyrics: "", plainLyrics: "" }), null);
});
