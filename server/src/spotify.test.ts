import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { deflateRawSync } from "node:zlib";

process.env.DATA_DIR ??= mkdtempSync(join(tmpdir(), "mementos-sp-"));
const sp = await import("./spotify.js");

/** Un .zip de verdad, con los ficheros comprimidos. */
export function zip(ficheros: Record<string, string>): Buffer {
  const partes: Buffer[] = [], central: Buffer[] = [];
  let pos = 0;
  for (const [nombre, texto] of Object.entries(ficheros)) {
    const n = Buffer.from(nombre), c = deflateRawSync(Buffer.from(texto));
    const l = Buffer.alloc(30); l.writeUInt32LE(0x04034b50, 0); l.writeUInt16LE(8, 8); l.writeUInt32LE(c.length, 18); l.writeUInt16LE(n.length, 26);
    const d = Buffer.alloc(46); d.writeUInt32LE(0x02014b50, 0); d.writeUInt16LE(8, 10); d.writeUInt32LE(c.length, 20); d.writeUInt16LE(n.length, 28); d.writeUInt32LE(pos, 42);
    partes.push(l, n, c); central.push(d, n); pos += 30 + n.length + c.length;
  }
  const cd = Buffer.concat(central), fin = Buffer.alloc(22);
  fin.writeUInt32LE(0x06054b50, 0); fin.writeUInt16LE(Object.keys(ficheros).length, 10); fin.writeUInt32LE(cd.length, 12); fin.writeUInt32LE(pos, 16);
  return Buffer.concat([...partes, cd, fin]);
}

const linea = (ts: string, ms: number, titulo: string | null, uri = "spotify:track:abc") =>
  ({ ts, ms_played: ms, ip_addr: "1.2.3.4", master_metadata_track_name: titulo, master_metadata_album_artist_name: "Artista", master_metadata_album_album_name: "Disco", spotify_track_uri: uri, episode_name: titulo ? null : "Un podcast" });

test("historial de Spotify: solo canciones de 30 s o más y sin duplicar", () => {
  const z = zip({ "Spotify Extended Streaming History/Streaming_History_Audio_2019_0.json": JSON.stringify([
    linea("2019-03-01T10:00:00Z", 200_000, "Una"), linea("2019-03-01T10:00:00Z", 200_000, "Una"),
    linea("2019-03-02T10:00:00Z", 10_000, "Saltada"), linea("2019-03-03T10:00:00Z", 900_000, null),
    linea("2020-05-01T10:00:00Z", 45_000, "Otra", "spotify:track:def"),
  ]) });
  const l = sp.leerHistorial(z);
  assert.deepEqual(l.map((m) => m.title), ["Una", "Otra"]);
  assert.equal(l[0].id, "sp:abc");
  assert.equal(sp.guardar(l), 2);
  assert.equal(sp.guardar(l), 0);
  assert.equal(sp.resumen().n, 2);
});

test("el paquete de un año se rechaza con una explicación", () => {
  assert.throws(() => sp.leerHistorial(zip({ "MyData/StreamingHistory_music_0.json": "[]" })), /ampliado/);
  assert.throws(() => sp.leerHistorial(Buffer.from("no soy un zip, soy texto y ya está, nada más que eso")), /zip/);
});
