// Navidrome cambia el identificador de una canción: lo apuntado con el antiguo coge la carátula actual.
import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { createServer } from "node:http";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "mementos-r-"));
const { db } = await import("./db.js");
const musica = await import("./musica.js");
const { datos, caratulas } = await import("./mementos.js");

test("una canción que ha cambiado de identificador", async () => {
  const cancion = { id: "nuevo", artist: "Fito", title: "Rojitas", album: "Disco", coverArt: "mf-nuevo", duration: 200 };
  const srv = createServer((q, r) => {
    const u = new URL(q.url!, "http://x");
    r.writeHead(200, { "content-type": "application/json" });
    r.end(JSON.stringify({ "subsonic-response": { status: "ok", searchResult3: { song: u.pathname.includes("search3") ? [cancion] : [] } } }));
  });
  await new Promise<void>((ok) => srv.listen(0, "127.0.0.1", ok));
  musica.guardar({ ...musica.config(), urlLocal: `http://127.0.0.1:${(srv.address() as { port: number }).port}`, usuario: "u" }, "p");
  db.prepare("INSERT INTO music_listens (song_id, title, artist, album, at) VALUES ('viejo', 'Rojitas', 'Fito', '', ?)").run(Date.now() - 1000);
  // Lo que quedó guardado del identificador antiguo
  db.prepare("INSERT INTO extra (clave, json, at) VALUES ('cancion:viejo', ?, ?)").run(JSON.stringify({ segundos: 1, genero: "", album: "Disco", caratula: "mf-viejo" }), Date.now());
  // Sigue con su identificador, pero lo guardado es una carátula vieja
  db.prepare("INSERT INTO music_listens (song_id, title, artist, album, at) VALUES ('nuevo', 'Rojitas', 'Fito', '', ?)").run(Date.now() - 500);
  db.prepare("INSERT INTO extra (clave, json, at) VALUES ('cancion:nuevo', ?, ?)").run(JSON.stringify({ segundos: 1, genero: "", album: "Disco", caratula: "mf-muy-viejo" }), Date.now());
  try {
    const d = await datos(0, Date.now() + 1000);
    assert.deepEqual([d.musica[0].id, d.musica[0].caratula], ["nuevo", "/api/musica/rest/getCoverArt?id=mf-nuevo&size=400"]);
    assert.equal(d.musica[1].caratula, "/api/musica/rest/getCoverArt?id=mf-nuevo&size=400");
    const c = await caratulas([{ id: "viejo", artista: "Fito", titulo: "Rojitas", album: "" }]);
    assert.equal(c.get("viejo"), "/api/musica/rest/getCoverArt?id=mf-nuevo&size=300");
  } finally {
    srv.close();
  }
});
