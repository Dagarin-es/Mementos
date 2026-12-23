import { test } from "node:test";
import assert from "node:assert/strict";
import { elegirFrase, valeArticulo } from "../src/mementos/wiki.ts";
import { BLOQUES } from "../src/mementos/calculo.ts";

test("hay 40 fichas distintas", () => {
  assert.equal(new Set(Object.values(BLOQUES).flat()).size, 40);
});

test("el artículo tiene que ser de eso y llamarse igual", () => {
  assert.ok(valeArticulo("Perfect Days", "pelicula", "Perfect Days (película)", "Perfect Days es una película japonesa de 2023."));
  assert.ok(!valeArticulo("Silo", "serie", "Silo", "Un silo es una construcción para almacenar grano."));
  assert.ok(!valeArticulo("Dune", "pelicula", "Dune: parte dos", "Es una película de 2024."));
});

test("elige la frase con más pinta de anécdota", () => {
  const texto = "Es una película japonesa estrenada en el año 2023 y dirigida por un cineasta alemán muy conocido.\n== Producción ==\n"
    + "En un principio iba a ser una serie de cortos documentales sobre los aseos públicos de Tokio. El reparto es japonés.";
  assert.match(elegirFrase(texto) ?? "", /iba a ser/);
  assert.equal(elegirFrase("Nada que contar."), null);
});
