import test from "node:test";
process.env.DATA_DIR ??= (await import("node:fs")).mkdtempSync((await import("node:path")).join((await import("node:os")).tmpdir(), "mementos-test13-"));
import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { mkdirSync, mkdtempSync, readFileSync, writeFileSync, existsSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { letraDeLrclib, letraDeSubsonic, letraPlana, parseLrc } from "./letras.js";
import { parseBusqueda, parseRelease, esperarTurno } from "./metadatos.js";
import * as et from "./etiquetas.js";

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

test("MusicBrainz: resultados de búsqueda y detalle de un release", () => {
  const id = "11111111-2222-3333-4444-555555555555";
  const b = parseBusqueda({ releases: [{ id, title: "Disco", date: "1994-05-01", country: "ES", "track-count": 10, "artist-credit": [{ name: "Grupo", joinphrase: " & " }, { name: "Otro", joinphrase: "" }] }, { id: "malo", title: "x" }] });
  assert.equal(b.length, 1);
  assert.deepEqual([b[0].titulo, b[0].artista, b[0].pistas], ["Disco", "Grupo & Otro", 10]);
  const r = parseRelease({
    id, title: "Disco", date: "1994-05-01", "artist-credit": [{ name: "Grupo" }],
    genres: [{ name: "rock", count: 2 }, { name: "pop", count: 5 }],
    media: [{ position: 1, tracks: [{ position: 1, title: "Uno", "artist-credit": [{ name: "Grupo" }] }, { position: 2, title: "Dos" }] }, { position: 2, tracks: [{ position: 1, title: "Tres" }] }],
  });
  assert.deepEqual([r.album, r.anio, r.genero, r.albumArtista], ["Disco", "1994", "pop", "Grupo"]);
  assert.deepEqual(r.pistas.map((p) => [p.disco, p.pista, p.titulo]), [[1, 1, "Uno"], [1, 2, "Dos"], [2, 1, "Tres"]]);
});

test("MusicBrainz: las peticiones se espacian", async () => {
  const t0 = Date.now();
  await esperarTurno(120); await esperarTurno(120); await esperarTurno(120);
  assert.ok(Date.now() - t0 >= 220);
});

test("etiquetas: validación y argumentos de ffmpeg", () => {
  assert.deepEqual(et.validarCampos({ title: "  Hola\n", year: "1999", track: "3/12", raro: "x", artist: "" }), { title: "Hola", year: "1999", track: "3/12" });
  assert.throws(() => et.validarCampos({ year: "99" }), /4 cifras/);
  assert.throws(() => et.validarCampos({ track: "x" }), /número/);
  assert.throws(() => et.validarCampos({}), /nada que cambiar/);
  const a = et.argsFfmpeg("/m/a.mp3", "/m/.t.mp3", { title: "T", year: "2001" });
  assert.ok(a.includes("title=T") && a.includes("date=2001") && a.includes("-id3v2_version"));
  assert.equal(a[a.length - 1], "/m/.t.mp3");
});

test("etiquetas: la ruta nunca sale de la carpeta de música", () => {
  const base = mkdtempSync(join(tmpdir(), "mus-"));
  mkdirSync(join(base, "Artista", "Disco"), { recursive: true });
  writeFileSync(join(base, "Artista", "Disco", "01.mp3"), "x");
  assert.equal(et.resolverRuta("Artista/Disco/01.mp3", base), join(base, "Artista", "Disco", "01.mp3"));
  assert.equal(et.resolverRuta("biblioteca/Artista/Disco/01.mp3", base), join(base, "Artista", "Disco", "01.mp3"));
  assert.equal(et.resolverRuta("../../etc/passwd", base), null);
  assert.equal(et.resolverRuta("Artista/Disco/02.mp3", base), null);
});

test("etiquetas: escribe en el archivo, guarda copia y se puede deshacer", { skip: !et.ffmpegDisponible() }, async () => {
  const base = mkdtempSync(join(tmpdir(), "mus-"));
  mkdirSync(join(base, "A", "D"), { recursive: true });
  const f = join(base, "A", "D", "01.mp3");
  const g = spawnSync("ffmpeg", ["-v", "error", "-y", "-f", "lavfi", "-i", "sine=frequency=440:duration=1", "-metadata", "title=Antes", "-metadata", "artist=Viejo", f]);
  assert.equal(g.status, 0);
  const tag = (k: string) => spawnSync("ffprobe", ["-v", "error", "-show_entries", `format_tags=${k}`, "-of", "default=nw=1:nk=1", f]).stdout.toString().trim();
  assert.equal(tag("title"), "Antes");
  const r = await et.aplicar([{ id: "s1", campos: { title: "Después", year: "2001" } }, { id: "s2", campos: { title: "x" } }], base, async (id) => (id === "s1" ? "A/D/01.mp3" : "no/existe.mp3"));
  assert.equal(r.cambiadas, 1);
  assert.equal(r.errores.length, 1);
  assert.equal(tag("title"), "Después");
  assert.equal(tag("artist"), "Viejo");
  assert.equal(tag("date"), "2001");
  assert.ok(et.listarLotes().some((l) => l.id === r.lote && !l.deshecho));
  const d = await et.deshacer(r.lote!);
  assert.equal(d.restauradas, 1);
  assert.equal(tag("title"), "Antes");
  await assert.rejects(() => et.deshacer(r.lote!), /ya está deshecho/);
  assert.ok(!readFileSync(f).includes(Buffer.from("Después")));
  assert.ok(existsSync(f));
});
