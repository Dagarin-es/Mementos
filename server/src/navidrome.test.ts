import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "navidrome-"));
const { db } = await import("./db.js");
const nd = await import("./navidrome.js");
const spotify = await import("./spotify.js");

const s = (mediaFileId: string, submissionTime: number) => ({ mediaFileId, submissionTime });
const ficha = async (id: string) => (id === "borrada" ? null : { title: "T " + id, artist: "A", album: "B", duration: 200 });
const filas = () => (db.prepare("SELECT song_id AS id, at, ms FROM music_listens ORDER BY at").all() as { id: string; at: number; ms: number }[]).map((f) => [f.id, f.at, f.ms]);

test("navidrome: solo añade lo que falta, y repetirlo no duplica", async () => {
  db.prepare("INSERT INTO music_listens (song_id, title, at) VALUES ('uno', 'T', 1000000000)").run();
  const historial = async () => [s("uno", 1000010), s("uno", 2000000), s("dos", 2000300), s("borrada", 2000600)];
  const r = await nd.importar(historial, ficha);
  assert.deepEqual([r.nuevas, r.total, r.sinCancion, r.error], [2, 4, 1, undefined]);
  assert.deepEqual(filas(), [["uno", 1000000000, 0], ["nd:uno", 2000000000, 200000], ["nd:dos", 2000300000, 200000]]);
  assert.equal((await nd.importar(historial, ficha)).nuevas, 0);
  // La escucha propia llega después (desde el móvil): la importada sobra
  db.prepare("INSERT INTO music_listens (song_id, title, at) VALUES ('dos', 'T', 2000330000)").run();
  assert.equal(spotify.quitarRepetidas(), 1);
  assert.equal(filas().filter((f) => f[0] === "nd:dos").length, 0);
});

test("navidrome: un fallo se cuenta, no revienta", async () => {
  const r = await nd.importar(async () => { throw new Error("Navidrome respondió HTTP 500"); }, ficha);
  assert.equal(r.error, "Navidrome respondió HTTP 500");
  assert.equal(r.enMarcha, false);
});
