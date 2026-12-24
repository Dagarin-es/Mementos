import { test } from "node:test";
import assert from "node:assert/strict";
import { calcular, encadenar, periodo, periodoPorDefecto, nombrePeriodo, BLOQUES, type Datos, type Ficha, type Que } from "../src/mementos/calculo.ts";

const AHORA = new Date(2026, 11, 22, 12).getTime();
const d = (m: number, dia: number, h = 12) => new Date(2026, m - 1, dia, h).getTime();
const TODO: Que[] = ["series", "pelis", "podcasts", "musica", "libros"];
const ficha = (x: Partial<Ficha>): Ficha => ({ tipo: "movie", titulo: "X", anio: 2020, poster: null, estado: "visto", nota: 0, vistoEn: 0, epsFechas: {}, revistas: [], autor: "", estreno: "", updatedAt: 0, ...x });
const DATOS: Datos = {
  podcasts: [{ feed: "f", titulo: "Pod", imagen: null }],
  terminados: [{ feed: "f", titulo: "Ep", at: d(11, 3), publicado: d(11, 3, 1), imagen: null }],
  escucha: [{ feed: "f", dia: "2026-11-03", ms: 3_600_000 }, { feed: "f", dia: "2026-10-03", ms: 3_600_000 }],
  musica: [1, 2, 3].map((n) => ({ titulo: `c${n}`, artista: n < 3 ? "A" : "B", album: "D", genero: "Rock", caratula: null, at: d(11, 3 + n), segundos: 200 })),
  fichas: [
    ficha({ titulo: "Peli", vistoEn: d(11, 4), nota: 9, duracion: 100, generos: ["Drama"] }),
    ficha({ titulo: "De estreno", vistoEn: d(11, 5), estreno: "2026-11-05" }),
    ficha({ tipo: "tv", titulo: "Serie", estado: "viendo", epsFechas: { "1x1": d(11, 6), "1x2": d(11, 7) }, emision: { "1x2": "2026-11-07" }, duracion: 50, generos: ["Drama"] }),
    ficha({ tipo: "book", titulo: "Sin fecha" }),
    ficha({ titulo: "Pendiente", estado: "pendiente", updatedAt: d(3, 1) }),
  ],
};

test("por defecto el mes anterior y, en diciembre, el año", () => {
  assert.equal(nombrePeriodo(periodoPorDefecto(AHORA)), "2026");
  assert.equal(nombrePeriodo(periodoPorDefecto(new Date(2026, 0, 5).getTime())), "diciembre de 2025");
  assert.equal(nombrePeriodo(periodo("semana", 1, AHORA)), "del 14 de diciembre al 20 de diciembre");
});

test("cifras del periodo; lo marcado con la fecha de estreno no cuenta", () => {
  const r = calcular(DATOS, periodo("mes", 1, AHORA), TODO, AHORA);
  assert.deepEqual([r.episodios, r.minPodcast, r.canciones, r.pelis, r.capitulos, r.libros, r.librosSinFecha], [1, 60, 3, 1, 1, 0, 1]);
  assert.equal(r.topArtistas[0].nombre, "A");
  assert.equal(r.minutos, 60 + 10 + 100 + 50);
  assert.equal(r.notaMedia, 9);
  assert.deepEqual(r.generos, [{ nombre: "Drama", pct: 100 }]);
  assert.equal(r.pendientes.masViejo?.nombre, "Pendiente");
});

test("lo no marcado no sale", () => {
  const r = calcular(DATOS, periodo("mes", 1, AHORA), ["musica"], AHORA);
  assert.deepEqual([r.episodios, r.pelis, r.capitulos, r.librosSinFecha, r.porQue], [0, 0, 0, 0, ["musica"]]);
});

test("pantallas por bloque, sin repetir la anterior; semana = cuatro", () => {
  const r = calcular(DATOS, periodo("mes", 1, AHORA), TODO, AHORA);
  const a = encadenar(r, [], () => 0);
  assert.equal(a.length, 9);
  const b = encadenar(r, a, () => 0);
  assert.ok(a[0] !== b[0] && a.at(-1) !== b.at(-1)); // portada y cierre cambian; un bloque con una sola opción se repite
  assert.equal(encadenar({ ...r, periodo: periodo("semana", 0, AHORA) }, []).length, 4);
  assert.equal(Object.values(BLOQUES).flat().length, 52);
});

test("páginas de libros y temas de podcasts", () => {
  const datos: Datos = { ...DATOS,
    podcasts: [{ feed: "f", titulo: "Pod", imagen: null, categoria: "History" }],
    fichas: [ficha({ tipo: "book", titulo: "Gordo", vistoEn: d(11, 4), paginas: 700 }), ficha({ tipo: "book", titulo: "Fino", vistoEn: d(11, 5), paginas: 120 }), ficha({ tipo: "book", titulo: "Sin dato", vistoEn: d(11, 6) })] };
  const r = calcular(datos, periodo("mes", 1, AHORA), TODO, AHORA);
  assert.deepEqual([r.paginas.total, r.paginas.libros, r.paginas.gordo?.nombre], [820, 2, "Gordo"]);
  assert.deepEqual(r.temas, [{ nombre: "Historia", min: 60, pct: 100 }]);
});
