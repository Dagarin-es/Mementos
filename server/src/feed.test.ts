import { test } from "node:test";
import assert from "node:assert/strict";
import { htmlToText, parseFeed, parseChapters, parseDuration } from "./feed.js";
import { parseOpml, writeOpml } from "./opml.js";

const FEED = `<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd" xmlns:podcast="https://podcastindex.org/namespace/1.0"
  xmlns:content="http://purl.org/rss/1.0/modules/content/">
<channel>
  <title>Mi podcast &amp; más</title>
  <itunes:author>Autora</itunes:author>
  <itunes:image href="https://ej.es/canal.jpg"/>
  <image><url>https://ej.es/viejo.jpg</url></image>
  <description><![CDATA[<p>Hola <b>mundo</b></p>]]></description>
  <item>
    <title>Episodio 2</title>
    <guid isPermaLink="false">ep-2</guid>
    <pubDate>Tue, 05 Mar 2024 10:00:00 +0100</pubDate>
    <enclosure url="https://ej.es/2.mp3" type="audio/mpeg" length="1"/>
    <itunes:image href="https://ej.es/ep2.jpg"/>
    <itunes:duration>1:02:03</itunes:duration>
    <podcast:chapters url="https://ej.es/2.json" type="application/json+chapters"/>
    <content:encoded><![CDATA[<p>Uno<br/>Dos</p>]]></content:encoded>
  </item>
  <item>
    <title>Sin audio</title>
  </item>
  <item>
    <title>Episodio 1</title>
    <enclosure url="https://ej.es/1.mp3" type="audio/mpeg"/>
    <itunes:duration>754</itunes:duration>
  </item>
</channel></rss>`;

test("lee el canal y los episodios con su carátula y capítulos", () => {
  const f = parseFeed(FEED);
  assert.equal(f.title, "Mi podcast & más");
  assert.equal(f.author, "Autora");
  assert.equal(f.imageUrl, "https://ej.es/canal.jpg");
  assert.equal(f.description, "Hola mundo");
  assert.equal(f.episodes.length, 2);
  const [e2, e1] = f.episodes;
  assert.equal(e2.guid, "ep-2");
  assert.equal(e2.imageUrl, "https://ej.es/ep2.jpg");
  assert.equal(e2.chaptersUrl, "https://ej.es/2.json");
  assert.equal(e2.durationSec, 3723);
  assert.equal(e2.pubDate, Date.UTC(2024, 2, 5, 9, 0, 0));
  assert.equal(e2.description, "Uno\nDos");
  assert.equal(e1.guid, "https://ej.es/1.mp3");
  assert.equal(e1.imageUrl, null);
  assert.equal(e1.durationSec, 754);
});

test("rechaza lo que no es un feed", () => {
  assert.throws(() => parseFeed("<html><body>hola</body></html>"));
});

test("capítulos: ordena y quita los que no van en el índice", () => {
  const c = parseChapters(JSON.stringify({
    version: "1.2.0",
    chapters: [
      { startTime: 60.5, title: "B", img: "https://ej.es/b.jpg" },
      { startTime: 0, title: "A" },
      { startTime: 30, title: "Oculto", toc: false },
    ],
  }));
  assert.deepEqual(c.map((x) => [x.startMs, x.title, x.imageUrl]), [[0, "A", null], [60500, "B", "https://ej.es/b.jpg"]]);
});

test("duraciones", () => {
  assert.equal(parseDuration("45"), 45);
  assert.equal(parseDuration("2:05"), 125);
  assert.equal(parseDuration("x"), 0);
});

test("OPML: anidados, sin repetir, y vuelta", () => {
  const d = parseOpml(`<opml version="1.0"><head><title>Pocket</title></head><body>
    <outline text="Grupo"><outline text="Uno" xmlUrl="https://a/1"/><outline title="Dos" xmlurl="https://a/2"/></outline>
    <outline text="Uno otra vez" xmlUrl="https://a/1"/></body></opml>`);
  assert.equal(d.title, "Pocket");
  assert.deepEqual(d.feeds, [{ url: "https://a/1", title: "Uno" }, { url: "https://a/2", title: "Dos" }]);
  const back = parseOpml(writeOpml("X", [{ title: "A & B", feed_url: "https://a/1?x=1&y=2" }]));
  assert.deepEqual(back.feeds, [{ url: "https://a/1?x=1&y=2", title: "A & B" }]);
});

test("descripciones: entidades con nombre, también dos veces codificadas", () => {
  assert.equal(htmlToText("Un episodio cada d&amp;iacute;a, tecnol&oacute;gica &laquo;as&iacute;&raquo;"), "Un episodio cada día, tecnológica «así»");
  assert.equal(htmlToText("&foo; queda igual"), "&foo; queda igual");
});

test("los enlaces de las notas no pierden la dirección", () => {
  assert.equal(htmlToText('Ver <a href="https://a.es/x_(1)">la <b>web</b></a> y <a href="https://www.b.es/">b.es</a>'), "Ver [la web](https://a.es/x_%281%29) y https://www.b.es/");
  assert.equal(htmlToText('<a href="mailto:x@a.es">Escríbenos</a> <a href="/relativo">aquí</a>'), "[Escríbenos](mailto:x@a.es) aquí");
});

test("quita etiquetas escapadas y atributos con «>» dentro", () => {
  assert.equal(htmlToText('&lt;span style=&quot;--x: eyJhIjoxfQ==&quot;&gt;Hola&lt;/span&gt; &lt;b&gt;mundo&lt;/b&gt;'), "Hola mundo");
  assert.equal(htmlToText('<span data-metadata="<!--(figmeta)eyJh(/figmeta)-->"></span><p>Hola</p>'), "Hola");
  assert.equal(htmlToText('<span style="a: \'>\'">Uno</span> <!-- fuera --> dos'), "Uno  dos");
  assert.equal(htmlToText("2 &lt; 3 y 5 &gt; 4"), "2 < 3 y 5 > 4");
});
