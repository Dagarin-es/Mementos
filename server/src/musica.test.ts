// Música: token y direcciones de Subsonic, lectura del ping, calidad y contraseña cifrada.
import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "mementos-test-"));
const m = await import("./musica.js");
const dbmod = await import("./db.js");

test("el token es md5(contraseña + sal), como en la documentación de Subsonic", () => {
  assert.equal(m.token("sesame", "c19b2d"), "26719a1196d2a940705a59634eb18eab");
});

test("normaliza direcciones", () => {
  assert.equal(m.normalizar("musica.ejemplo.es/"), "https://musica.ejemplo.es");
  assert.equal(m.normalizar(" http://192.168.1.20:4533/rest "), "http://192.168.1.20:4533");
  assert.equal(m.normalizar("https://x.es/navidrome/"), "https://x.es/navidrome");
  assert.equal(m.normalizar("  "), null);
});

test("la llamada lleva el token y nunca la contraseña", () => {
  const u = m.urlLlamada("http://nas:4533/", "ping", "dani", "sesame", "c19b2d")!;
  assert.equal(u.pathname, "/rest/ping.view");
  assert.equal(u.searchParams.get("t"), "26719a1196d2a940705a59634eb18eab");
  assert.equal(u.searchParams.get("s"), "c19b2d");
  assert.equal(u.searchParams.get("p"), null);
  assert.ok(!u.toString().includes("sesame"));
});

test("lee el ping", () => {
  const ok = m.leerPing("En casa", "http://nas", JSON.stringify({ "subsonic-response": { status: "ok", version: "1.16.1", type: "navidrome", serverVersion: "0.54.5", openSubsonic: true } }), 12);
  assert.equal(ok.ok, true);
  assert.equal(ok.servidor, "navidrome");
  assert.equal(ok.openSubsonic, true);
  const mal = m.leerPing("Fuera", "https://x", JSON.stringify({ "subsonic-response": { status: "failed", error: { code: 40, message: "Wrong" } } }), 3);
  assert.equal(mal.ok, false);
  assert.equal(mal.error, "usuario o contraseña incorrectos");
  assert.equal(m.leerPing("x", "y", "<html></html>", 1).ok, false);
});

test("calidad según la red", () => {
  const c = m.limpiar({ formatoWifi: "original", kbpsWifi: 0, formatoDatos: "opus", kbpsDatos: 96 });
  assert.deepEqual(m.parametrosCalidad(c, true), {});
  assert.deepEqual(m.parametrosCalidad(c, false), { format: "opus", maxBitRate: "96" });
});

test("limpia lo que llega del navegador", () => {
  const c = m.limpiar({ urlLocal: "nas:4533/", usuario: "  dani ", timeoutSeg: 999, formatoWifi: "wav", kbpsDatos: 77, certPropio: "sí" });
  assert.equal(c.urlLocal, "https://nas:4533");
  assert.equal(c.usuario, "dani");
  assert.equal(c.timeoutSeg, 15);
  assert.equal(c.formatoWifi, "original");
  assert.equal(c.kbpsDatos, 128);
  assert.equal(c.certPropio, false);
});

test("la contraseña se guarda cifrada y se recupera", () => {
  assert.equal(m.tienePassword(), false);
  m.guardar(m.limpiar({ usuario: "dani", urlLocal: "http://nas:4533" }), "sesame");
  assert.equal(m.password(), "sesame");
  assert.equal(m.config().usuario, "dani");
  const { db } = dbmod;
  const guardado = (db.prepare("SELECT value FROM settings WHERE key = 'musica_password'").get() as { value: string }).value;
  assert.ok(!guardado.includes("sesame"), "no está en claro");
  m.guardar(m.config()); // sin tocar la contraseña
  assert.equal(m.password(), "sesame");
  m.guardar(m.config(), ""); // borrarla
  assert.equal(m.tienePassword(), false);
});


test("la biblioteca solo deja pasar métodos conocidos", () => {
  assert.ok(m.METODOS_BIBLIOTECA.has("getAlbum"));
  assert.ok(m.METODOS_BIBLIOTECA.has("stream"));
  assert.ok(!m.METODOS_BIBLIOTECA.has("deleteUser"));
  assert.ok(!m.METODOS_BIBLIOTECA.has("ping"));
});

test("sin servidor configurado la biblioteca avisa", async () => {
  m.guardar(m.CONFIG_INICIAL, "");
  await assert.rejects(() => m.biblioteca("getAlbumList2", {}), /Falta configurar/);
  await assert.rejects(() => m.biblioteca("deleteUser", {}), /no permitido/);
});

test("la biblioteca pide al servidor con token (sin contraseña), solo los parámetros permitidos, y reenvía Range", async () => {
  const http = await import("node:http");
  const visto: { url: string; range?: string }[] = [];
  const srv = http.createServer((req, res) => {
    visto.push({ url: req.url ?? "", range: req.headers.range });
    res.setHeader("content-type", "application/json");
    res.statusCode = req.headers.range ? 206 : 200;
    res.end(JSON.stringify({ "subsonic-response": { status: "ok", version: "1.16.1" } }));
  });
  await new Promise<void>((r) => srv.listen(0, "127.0.0.1", () => r()));
  const puerto = (srv.address() as { port: number }).port;
  m.guardar({ ...m.CONFIG_INICIAL, urlLocal: `http://127.0.0.1:${puerto}`, usuario: "dani" }, "sesame");
  const r = await m.biblioteca("getAlbum", { id: "abc", u: "otro", t: "falso", maldad: "x" }, "bytes=0-9");
  const cuerpo = await new Promise<string>((ok) => { let d = ""; r.stream.on("data", (c) => (d += c)); r.stream.on("end", () => ok(d)); });
  srv.close();
  assert.equal(r.status, 206);
  assert.match(cuerpo, /"status":"ok"/);
  const u = new URL(`http://x${visto[0].url}`);
  assert.equal(u.pathname, "/rest/getAlbum.view");
  assert.equal(u.searchParams.get("id"), "abc");
  assert.equal(u.searchParams.get("u"), "dani");
  assert.equal(u.searchParams.get("maldad"), null);
  assert.notEqual(u.searchParams.get("t"), "falso");
  assert.ok(!visto[0].url.includes("sesame"));
  assert.equal(visto[0].range, "bytes=0-9");
});

test("la biblioteca deja pasar la edición de playlists con parámetros repetidos", async () => {
  const http = await import("node:http");
  let visto = "";
  const srv = http.createServer((req, res) => { visto = req.url ?? ""; res.setHeader("content-type", "application/json"); res.end("{}"); });
  await new Promise<void>((r) => srv.listen(0, "127.0.0.1", () => r()));
  const puerto = (srv.address() as { port: number }).port;
  m.guardar({ ...m.CONFIG_INICIAL, urlLocal: `http://127.0.0.1:${puerto}`, usuario: "dani" }, "sesame");
  const r = await m.biblioteca("updatePlaylist", { playlistId: "p1", songIdToAdd: ["a", "b"], songIndexToRemove: ["0", "3"], otro: "x" });
  await new Promise<void>((ok) => { r.stream.on("data", () => {}); r.stream.on("end", () => ok()); });
  srv.close();
  const u = new URL(`http://x${visto}`);
  assert.deepEqual(u.searchParams.getAll("songIdToAdd"), ["a", "b"]);
  assert.deepEqual(u.searchParams.getAll("songIndexToRemove"), ["0", "3"]);
  assert.equal(u.searchParams.get("otro"), null);
});

test("las estadísticas de música suman reproducciones y tiempo", () => {
  m.apuntarEscucha({ id: "s1", title: "Una", artist: "A", album: "B", ms: 20_000, reproduccion: false });
  m.apuntarEscucha({ id: "s1", title: "Una", artist: "A", album: "B", ms: 40_000, reproduccion: true });
  m.apuntarEscucha({ id: "s1", title: "Una", artist: "A", album: "B", ms: 10_000, reproduccion: true });
  const e = m.estadisticaCancion("s1")!;
  assert.equal(e.plays, 2);
  assert.equal(e.listened_ms, 70_000);
  assert.ok(e.last_played > 0);
  assert.equal(m.estadisticasMusica().top[0].song_id, "s1");
  assert.throws(() => m.apuntarEscucha({ id: "", title: "x", ms: 1, reproduccion: false }));
});

test("sube la carátula de una playlist a la API propia de Navidrome", async () => {
  const http = await import("node:http");
  const vistos: { url: string; auth?: string; cuerpo: string }[] = [];
  const srv = http.createServer((req, res) => {
    const t: Buffer[] = [];
    req.on("data", (c) => t.push(c));
    req.on("end", () => {
      vistos.push({ url: req.url ?? "", auth: req.headers["x-nd-authorization"] as string | undefined, cuerpo: Buffer.concat(t).toString("latin1") });
      res.setHeader("content-type", "application/json");
      res.end(req.url === "/auth/login" ? JSON.stringify({ token: "TK" }) : "{}");
    });
  });
  await new Promise<void>((r) => srv.listen(0, "127.0.0.1", () => r()));
  const puerto = (srv.address() as { port: number }).port;
  m.guardar({ ...m.CONFIG_INICIAL, urlLocal: `http://127.0.0.1:${puerto}`, usuario: "dani" }, "sesame");
  const png = Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), Buffer.from("datos")]);
  const r = await m.subirCaratulaLista("pl-1", png);
  srv.close();
  assert.equal(r.ok, true);
  assert.match(r.texto, /^HTTP 200/);
  assert.equal(vistos[0].url, "/auth/login");
  assert.match(vistos[0].cuerpo, /"username":"dani"/);
  assert.equal(vistos[1].url, "/api/playlist/pl-1/image");
  assert.equal(vistos[1].auth, "Bearer TK");
  assert.match(vistos[1].cuerpo, /name="image"; filename="portada.png"/);
  await assert.rejects(() => m.subirCaratulaLista("../x", png), /no válida/);
  await assert.rejects(() => m.subirCaratulaLista("pl-1", Buffer.from("no es png")), /PNG/);
});

test("valoración: de mi escala de 10 a las 5 estrellas de Navidrome", () => {
  const casos: [number, number][] = [[0, 0], [1, 1], [2, 1], [3, 2], [4, 2], [5, 3], [6, 3], [7, 4], [8, 4], [9, 5], [10, 5]];
  for (const [mia, nd] of casos) assert.equal(m.notaANavidrome(mia), nd, `${mia} → ${nd}`);
});

test("valoración de canciones: guardar, cambiar, listar por mínimo y quitar", () => {
  m.guardarNota({ id: "s1", nota: 8, titulo: "Uno", artista: "A", album: "X", albumId: "al1", caratula: "c1", segundos: 200 });
  m.guardarNota({ id: "s2", nota: 7, titulo: "Dos" });
  m.guardarNota({ id: "s1", nota: 9, titulo: "Uno" });
  assert.deepEqual(m.notasCanciones(8).map((n) => [n.song_id, n.rating]), [["s1", 9]]);
  assert.equal(m.notasCanciones().length, 2);
  assert.throws(() => m.guardarNota({ id: "s3", nota: 7.5 }), /sin medias/);
  assert.throws(() => m.guardarNota({ id: "s3", nota: 11 }), /sin medias/);
  m.guardarNota({ id: "s1", nota: 0 });
  assert.equal(m.notasCanciones().length, 1);
});
