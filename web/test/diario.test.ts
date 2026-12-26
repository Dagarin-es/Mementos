import { test } from "node:test";
import assert from "node:assert/strict";
import { diasDe, cifrasMes, primero, limitarNota } from "../src/mementos/diario.ts";
import type { Datos, Ficha } from "../src/mementos/calculo.ts";

const t = (d: number, h = 18, m = 30) => new Date(2026, 11, d, h, m).getTime();
const ficha = (o: Partial<Ficha>): Ficha => ({ tipo: "movie", titulo: "X", anio: 0, poster: null, estado: "visto", nota: 0, vistoEn: 0, epsFechas: {}, revistas: [], autor: "", estreno: "", updatedAt: 0, ...o }) as Ficha;
const datos: Datos = {
  podcasts: [{ id: 3, feed: "f", titulo: "Sonidos", imagen: null }],
  terminados: [{ epId: 9, feed: "f", titulo: "El eco", at: t(20), publicado: 0, imagen: null }],
  escucha: [{ feed: "f", dia: "2026-12-20", ms: 30 * 60_000 }, { feed: "f", dia: "2026-12-21", ms: 10 * 60_000 }],
  musica: [0, 1, 2].map((i) => ({ id: "s" + i, titulo: i ? "Dos" : "Uno", artista: "Faroles", album: "", genero: "", at: t(20, 12, i + 1), segundos: 200, caratula: i ? "c.jpg" : null })),
  fichas: [
    ficha({ id: 1, titulo: "Faro", vistoEn: t(21, 12, 0), nota: 8, duracion: 100 }),
    ficha({ id: 2, tipo: "tv", titulo: "Puerto", estado: "viendo", duracion: 45, epsFechas: { "1x2": t(20, 23, 0), "1x1": t(20, 22, 0), "1x3": new Date(2026, 11, 19, 12).getTime() }, emision: { "1x3": "2026-12-19" } }),
  ],
};
const dias = diasDe(datos, t(1, 0, 0), t(30));

test("cada día junta lo suyo, con su destino", () => {
  assert.deepEqual(Object.keys(dias).sort(), ["2026-12-20", "2026-12-21"]);
  const d = dias["2026-12-20"];
  assert.deepEqual(d.map((e) => e.clase), ["s", "p", "m"]);
  assert.equal(d[0].detalle, "2 capítulos · desde T1·E1");
  assert.equal(d[0].min, 90);
  assert.deepEqual(d[1].destino, { tipo: "episodio", id: 9, clase: "p" });
  assert.equal(d[2].titulo, "3 canciones");
  assert.equal(d[2].imagen, "c.jpg");
  assert.equal(d[2].canciones?.[0].veces, 2);
});

test("lo escuchado sin terminar también sale; una fecha a mediodía no enseña hora", () => {
  const d = dias["2026-12-21"];
  assert.equal(d.find((e) => e.clase === "p")?.detalle, "Podcast · 10 min");
  assert.equal(d.find((e) => e.clase === "f")?.hora, "");
  assert.equal(d.find((e) => e.clase === "f")?.detalle, "Película vista · ★ 8");
});

test("las cifras del mes", () => {
  const c = cifrasMes(dias, "2026-12");
  assert.equal(c.dias, 2);
  assert.equal(c.racha, 2);
  assert.equal(c.porClase.m.n, 3);
  assert.equal(c.porClase.s.min, 90);
  assert.equal(c.top?.titulo, "Faro");
  assert.ok(primero(datos) < t(20));
});

test("la nota del día no pasa de 70 letras ni de un salto de línea, y las antiguas no se recortan", () => {
  assert.equal(limitarNota("a".repeat(100), "").length, 70);
  assert.equal(limitarNota("uno\ndos\ntres", "uno\ndos\n"), "uno\ndos tres");
  const vieja = "b".repeat(200);
  assert.equal(limitarNota(vieja + "c", vieja), vieja);
  assert.equal(limitarNota(vieja.slice(1), vieja), vieja.slice(1));
});
