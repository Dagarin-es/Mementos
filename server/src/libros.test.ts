import { test } from "node:test";
import assert from "node:assert/strict";
import os from "node:os";
import path from "node:path";
import fs from "node:fs";

process.env.DATA_DIR = fs.mkdtempSync(path.join(os.tmpdir(), "mementos-libros-"));
const { parseOpds, resultadosGoogle, resultadosOpenLibrary, volcarCalibre, guardarPortada } = await import("./libros.js");
const diario = await import("./diario.js");

const OPDS = `<?xml version="1.0" encoding="UTF-8"?>
<feed xmlns="http://www.w3.org/2005/Atom" xmlns:dcterms="http://purl.org/dc/terms/">
  <link rel="next" href="/opds/books/letter/00?offset=60" type="application/atom+xml"/>
  <entry><title>Autores</title><id>urn:autores</id><link rel="subsection" href="/opds/author"/></entry>
  <entry>
    <title>La sombra del viento</title><id>urn:uuid:1111</id>
    <author><name>Carlos Ruiz Zafón</name></author>
    <published>2001-04-12T00:00:00+00:00</published>
    <summary>Barcelona, 1945 &amp; algo m&#225;s.</summary>
    <link rel="http://opds-spec.org/image" href="/opds/cover/1" type="image/jpeg"/>
    <link rel="http://opds-spec.org/acquisition" href="/opds/download/1/epub/" type="application/epub+zip"/>
  </entry>
  <entry>
    <title>Sin autor ni fecha</title><id>urn:uuid:2222</id><published>0101-01-01T00:00:00+00:00</published>
    <link rel="http://opds-spec.org/acquisition" href="/opds/download/2/epub/"/>
  </entry>
</feed>`;

test("OPDS: solo libros, con autor, año, carátula y página siguiente", () => {
  const r = parseOpds(OPDS, "http://calibre.local:8083/opds/books/letter/00");
  assert.equal(r.libros.length, 2); // «Autores» es una carpeta
  assert.equal(r.libros[0].titulo, "La sombra del viento");
  assert.equal(r.libros[0].autor, "Carlos Ruiz Zafón");
  assert.equal(r.libros[0].anio, 2001);
  assert.equal(r.libros[0].poster, "http://calibre.local:8083/opds/cover/1");
  assert.match(r.libros[0].sinopsis, /^Barcelona, 1945 & algo más\.$/);
  assert.equal(r.libros[1].anio, 0);
  assert.equal(r.siguiente, "http://calibre.local:8083/opds/books/letter/00?offset=60");
});

test("Google Books: ISBN, autores, año y carátula https", () => {
  const r = resultadosGoogle({ items: [{ id: "abc", volumeInfo: { title: "Los pilares de la Tierra", authors: ["Ken Follett"], publishedDate: "2010-05-01",
    industryIdentifiers: [{ type: "ISBN_10", identifier: "8401337208" }, { type: "ISBN_13", identifier: "9788401337208" }], pageCount: 1040, imageLinks: { thumbnail: "http://x/y.jpg" } } }, { id: "z", volumeInfo: {} }] });
  assert.equal(r.length, 1);
  assert.deepEqual([r[0].extId, r[0].autor, r[0].anio, r[0].poster, r[0].paginas], ["isbn:9788401337208", "Ken Follett", 2010, "https://x/y.jpg", 1040]);
});

test("Open Library: portada por id de carátula", () => {
  const r = resultadosOpenLibrary({ docs: [{ key: "/works/OL1W", title: "Don Quijote", author_name: ["Cervantes"], first_publish_year: 1605, cover_i: 42 }] });
  assert.equal(r[0].poster, "https://covers.openlibrary.org/b/id/42-M.jpg");
  assert.equal(r[0].extId, "ol:/works/OL1W");
});

test("Importar de Calibre: leídos sin fecha, sin duplicar ni pisar lo que ya hay", () => {
  const libros = [
    { extId: "calibre:urn:uuid:1", titulo: "Libro A", autor: "Ana", anio: 2000, poster: null, sinopsis: "", leido: true },
    { extId: "calibre:urn:uuid:2", titulo: "Libro B", autor: "Beto", anio: 0, poster: null, sinopsis: "", leido: false },
  ];
  assert.deepEqual(volcarCalibre(libros), { nuevos: 2, existentes: 0 });
  const a = diario.lista("book").find((x) => x.titulo === "Libro A")!;
  assert.equal(a.estado, "visto"); assert.equal(a.visto_en, 0); // sin fecha, no «hoy»
  assert.equal(diario.lista("book").find((x) => x.titulo === "Libro B")!.estado, "pendiente");
  diario.cambiar(a.id, { nota: 9, comentario: "Genial" });
  assert.deepEqual(volcarCalibre(libros), { nuevos: 0, existentes: 2 });
  const despues = diario.uno(a.id)!;
  assert.equal(despues.nota, 9); assert.equal(despues.comentario, "Genial");
});

test("OPDS: si solo hay miniatura, se usa", () => {
  const r = parseOpds(`<feed><entry><title>X</title><id>u:1</id><link rel="http://opds-spec.org/image/thumbnail" href="/opds/cover/9"/><link rel="http://opds-spec.org/acquisition" href="/d"/></entry></feed>`, "http://c:8083/opds/x");
  assert.equal(r.libros[0].poster, "http://c:8083/opds/cover/9");
});

test("Carátula: se baja con usuario y contraseña y se guarda en el servidor", async () => {
  const { createServer } = await import("node:http");
  const png = Buffer.alloc(400, 1);
  const srv = createServer((req, res) => {
    if (req.headers.authorization !== "Basic " + Buffer.from("ana:clave").toString("base64")) { res.statusCode = 401; return res.end(); }
    res.setHeader("Content-Type", "image/jpeg"); res.end(png);
  }).listen(0);
  const port = (srv.address() as { port: number }).port;
  try {
    assert.equal(await guardarPortada(`http://127.0.0.1:${port}/c/1`, "", ""), null); // sin credenciales no hay portada
    assert.match((await guardarPortada(`http://127.0.0.1:${port}/c/1`, "ana", "clave"))!, /^\/api\/portadas\/[a-f0-9]{20}\.jpg$/);
  } finally { srv.close(); }
});
