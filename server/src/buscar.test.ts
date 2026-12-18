import { test } from "node:test";
import assert from "node:assert/strict";
import { juntar, parseApple, parseFyyd } from "./buscar.js";

test("lee Apple Podcasts y descarta los que no tienen feed", () => {
  const r = parseApple({ results: [{ collectionName: "Hoy por Hoy", artistName: "SER", feedUrl: "https://a.es/feed", artworkUrl600: "https://a.es/i.jpg" }, { collectionName: "Sin feed" }] });
  assert.equal(r.length, 1);
  assert.equal(r[0].title, "Hoy por Hoy");
  assert.equal(r[0].imageUrl, "https://a.es/i.jpg");
});

test("lee fyyd", () => {
  const r = parseFyyd({ data: [{ title: "Hoy por Hoy", xmlURL: "http://www.a.es/feed/", author: "SER", smallImageURL: "https://f/i.png" }] });
  assert.equal(r[0].fuente, "fyyd");
  assert.equal(r[0].author, "SER");
  assert.deepEqual(parseFyyd(null), []);
});

test("junta alternando y quita repetidos", () => {
  const h = (title: string, feedUrl: string, fuente: string) => ({ title, author: null, feedUrl, imageUrl: null, fuente });
  const r = juntar([[h("A", "https://a.es/feed", "Apple Podcasts"), h("B", "https://b.es/f", "Apple Podcasts")], [h("A", "http://www.a.es/feed/", "fyyd"), h("C", "https://c.es/f", "fyyd")]]);
  assert.deepEqual(r.map((x) => x.title), ["A", "B", "C"]);
});
