import assert from "node:assert/strict";
import { test } from "node:test";
import { claveCancion, claveEnDisco } from "./casar.js";

test("casa las canciones aunque Spotify añada coletillas", () => {
  assert.equal(claveCancion("Isaac Hayes", "Theme From Shaft - Remastered 2009"), claveCancion("Isaac Hayes", "Theme from Shaft"));
  assert.equal(claveCancion("Santana", "Smooth (feat. Rob Thomas)"), claveCancion("Santana feat. Rob Thomas", "Smooth"));
  assert.equal(claveCancion("Queen", "Under Pressure - Remastered"), claveCancion("Queen & David Bowie", "Under Pressure"));
  assert.equal(claveCancion("Sting/Stephen Fitzmaurice", "Moon Over Bourbon Street (2011 Remix)"), claveCancion("Sting", "Moon Over Bourbon Street - 2011 Remix"));
  assert.equal(claveCancion("The Jackson 5", "ABC"), claveCancion("Jackson 5", "ABC"));
});

test("no confunde títulos distintos", () => {
  assert.notEqual(claveCancion("Queen", "Play the Game"), claveCancion("Queen", "The Game"));
  assert.notEqual(claveCancion("A", "Uno - Dos"), claveCancion("A", "Uno"));
});

test("segunda oportunidad por disco y título", () => {
  assert.equal(claveEnDisco("Shaft (Deluxe Edition)", "Theme From Shaft - Remastered 2009"), claveEnDisco("Shaft", "Theme from Shaft"));
});
