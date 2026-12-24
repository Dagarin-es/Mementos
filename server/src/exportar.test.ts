import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync, writeFileSync } from "node:fs";
import { execFileSync } from "node:child_process";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "mem-exp-"));
const x = await import("./exportar.js");
const { porSubir } = await import("./trakt.js");
const { writeOpml, parseOpml } = await import("./opml.js");

const t = Date.parse("2026-05-03T12:00:00Z");
const item = (o: Record<string, unknown>) => ({ id: 1, tipo: "movie", tmdb_id: 603, titulo: "Matrix, la", anio: 1999, estado: "visto", nota: 9, comentario: "", visto_en: t, eps: [], eps_fechas: {}, total_eps: 0, revistas: [], autor: "", ext_id: "", updated_at: t, ...o }) as any;

test("letterboxd: comillas, nota de 10 y la vuelta a ver", () => {
  const l = x.letterboxd([item({ revistas: [t + 86_400_000] })]).split("\r\n");
  assert.equal(l[1], '603,"Matrix, la",1999,2026-05-03,9,false,');
  assert.equal(l[2], '603,"Matrix, la",1999,2026-05-04,9,true,');
});
test("goodreads: estantes, estrellas de 5 e ISBN", () => {
  const l = x.goodreads([item({ tipo: "book", titulo: "Duna", autor: "Frank Herbert", ext_id: "isbn:9788466353779" })]).split("\r\n");
  assert.equal(l[1], "Duna,Frank Herbert,,9788466353779,5,2026/05/03,2026/05/03,read,read,,1");
});
test("una celda que parece fórmula no se ejecuta en la hoja", () => assert.equal(x.fila(["=1+1"]), "'=1+1"));
test("el zip se abre y trae los ficheros", () => {
  const f = join(process.env.DATA_DIR!, "a.zip");
  writeFileSync(f, x.zip(x.ficherosM3u([{ nombre: "Ñu/1", canciones: [{ titulo: "T", artista: "A", album: "D", segundos: 3, ruta: "", sufijo: "flac" }] }])));
  assert.match(execFileSync("python3", ["-I", "-c", "import sys,zipfile;z=zipfile.ZipFile(sys.argv[1]);assert z.testzip() is None;print(z.namelist()[0]);print(z.read(z.namelist()[0]).decode())", f]).toString(), /Ñu 1\.m3u8\n#EXTM3U\n#EXTINF:3,A - T\nA\/D\/T\.flac/);
});
test("opml con carpetas: se vuelve a leer sin repetir", () => {
  const p = { title: "P", feed_url: "https://a/f" };
  const o = writeOpml("M", [p, { title: "Q", feed_url: "https://b/f" }], [{ nombre: "Historia", podcasts: [p] }]);
  assert.match(o, /<outline text="Historia" title="Historia">/);
  assert.equal(parseOpml(o).feeds.length, 2);
});
test("subir a Trakt: solo lo que falta, sin duplicar", () => {
  const vacio = { pelis: new Set<number>(), caps: new Set<string>(), notasPelis: new Set<number>(), notasSeries: new Set<number>(), pendPelis: new Set<number>(), pendSeries: new Set<number>(), series: new Set<number>() };
  const serie = item({ tipo: "tv", tmdb_id: 5, estado: "viendo", nota: 0, eps: ["1x1", "1x2"], eps_fechas: { "1x1": t } });
  const s = porSubir([item({}), serie, item({ tmdb_id: 7, estado: "pendiente", nota: 0 })], { ...vacio, caps: new Set(["5:1x1"]) });
  assert.deepEqual(s.map((a) => [a.que, a.cuantos]), [["vistos", 2], ["notas", 1], ["pendientes", 1]]);
  assert.deepEqual((s[0].cuerpo.shows[0] as any).seasons, [{ number: 1, episodes: [{ number: 2, watched_at: "released" }] }]);
  assert.equal(porSubir([item({})], { ...vacio, pelis: new Set([603]), notasPelis: new Set([603]) }).length, 0);
});
