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

