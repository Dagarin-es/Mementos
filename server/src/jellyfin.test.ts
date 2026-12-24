// Jellyfin: plan (películas, series, capítulos), pendientes, visto que no pisa fechas y «vuelto a ver».
import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "mementos-jf-"));
await import("./db.js");
const j = await import("./jellyfin.js");
const d = await import("./diario.js");

const DIA = 86_400_000;
const iso = (t: number) => new Date(t).toISOString();

test("la clave no sale en claro y las direcciones se limpian", () => {
  assert.equal(j.estado().tieneClave, false);
  j.guardar({ urlCasa: " http://192.168.1.10:8096/ ", urlFuera: "https://jf.ejemplo.es//", clave: " abc " });
  const e = j.estado();
  assert.equal(e.urlCasa, "http://192.168.1.10:8096");
  assert.equal(e.urlFuera, "https://jf.ejemplo.es");
  assert.equal(e.tieneClave, true);
  assert.equal(JSON.stringify(e).includes("abc"), false);
  j.quitarClave();
  assert.equal(j.estado().tieneClave, false);
});

test("planDe cruza por id de TMDB, cuenta los que no lo tienen y ignora especiales", () => {
  const { plan, sinId } = j.planDe(
    [{ Name: "Peli A", ProductionYear: 2020, ProviderIds: { Tmdb: "11" }, UserData: { Played: true, LastPlayedDate: iso(5 * DIA) } },
     { Name: "Sin id", ProviderIds: {}, UserData: { Played: true } },
     { Name: "Peli B", ProviderIds: { Tmdb: "12" }, UserData: { Played: false } }],
    [{ Id: "s1", Name: "Serie", ProductionYear: 2019, ProviderIds: { Tmdb: "21" }, UserData: { Played: false } }],
    [{ SeriesId: "s1", ParentIndexNumber: 1, IndexNumber: 1, UserData: { LastPlayedDate: iso(2 * DIA) } },
     { SeriesId: "s1", ParentIndexNumber: 1, IndexNumber: 2, UserData: { LastPlayedDate: iso(3 * DIA) } },
     { SeriesId: "s1", ParentIndexNumber: 0, IndexNumber: 1, UserData: { LastPlayedDate: iso(9 * DIA) } },
     { SeriesId: "otra", ParentIndexNumber: 1, IndexNumber: 1, UserData: {} }],
  );
  assert.equal(sinId, 1);
  assert.equal(plan.length, 3);
  const a = plan.find((p) => p.tmdbId === 11)!;
  assert.equal(a.visto, true); assert.equal(a.ultima, 5 * DIA);
  assert.equal(plan.find((p) => p.tmdbId === 12)!.visto, false);
  const s = plan.find((p) => p.tmdbId === 21)!;
  assert.deepEqual(s.eps.sort(), ["1x1", "1x2"]);
  assert.equal(s.visto, true); assert.equal(s.ultima, 3 * DIA);
});

test("lo no visto entra como pendiente; lo visto, con su fecha; una segunda vez no inventa repeticiones", async () => {
  const peli = (visto: boolean, ultima: number) => ({ tipo: "movie" as const, tmdbId: 101, titulo: "Peli", anio: 2020, visto, ultima, completa: false, eps: [], fechas: {} });
  assert.equal(await j.aplicar(peli(false, 0), 0), "nuevo");
  const id = (await import("./db.js")).db.prepare("SELECT id FROM media_items WHERE tmdb_id = 101").get() as { id: number };
  assert.equal(d.uno(id.id)!.estado, "pendiente");
  // Se ve en Jellyfin: pasa a visto con esa fecha
  assert.equal(await j.aplicar(peli(true, 10 * DIA), 0), "actualizado");
  assert.equal(d.uno(id.id)!.estado, "visto"); assert.equal(d.uno(id.id)!.visto_en, 10 * DIA);
  // Misma fecha otra vez: nada
  assert.equal(await j.aplicar(peli(true, 10 * DIA), 10 * DIA), "igual");
  // La ve otra vez, otro día: «vuelta a ver»
  assert.equal(await j.aplicar(peli(true, 40 * DIA), 10 * DIA), "actualizado");
  assert.deepEqual(d.uno(id.id)!.revistas, [40 * DIA]);
  assert.equal(d.uno(id.id)!.visto_en, 10 * DIA); // la primera fecha no se pisa
});

test("la primera sincronización de algo ya visto aquí no añade repeticiones, y no pisa su fecha", async () => {
  d.crear({ tipo: "movie", tmdb_id: 102, titulo: "Vista antes", anio: 2018, estado: "visto", visto_en: 3 * DIA });
  const p = { tipo: "movie" as const, tmdbId: 102, titulo: "Vista antes", anio: 2018, visto: true, ultima: 50 * DIA, completa: false, eps: [], fechas: {} };
  assert.equal(await j.aplicar(p, 0), "igual");
  const it = (await import("./db.js")).db.prepare("SELECT id FROM media_items WHERE tmdb_id = 102").get() as { id: number };
  assert.equal(d.uno(it.id)!.visto_en, 3 * DIA); assert.deepEqual(d.uno(it.id)!.revistas, []);
});

test("series: rellena capítulos sin pisar fechas y pasa a vista si Jellyfin dice que está entera", async () => {
  const serie = (eps: string[], completa: boolean) => ({ tipo: "tv" as const, tmdbId: 201, titulo: "Serie", anio: 2021, visto: eps.length > 0 || completa, ultima: 7 * DIA,
    completa, eps, fechas: Object.fromEntries(eps.map((k, i) => [k, (i + 1) * DIA])) });
  assert.equal(await j.aplicar(serie([], false), 0), "nuevo");
  const row = (await import("./db.js")).db.prepare("SELECT id FROM media_items WHERE tmdb_id = 201").get() as { id: number };
  assert.equal(d.uno(row.id)!.estado, "pendiente");
  assert.equal(await j.aplicar(serie(["1x1", "1x2"], false), 0), "actualizado");
  assert.equal(d.uno(row.id)!.estado, "viendo"); assert.deepEqual(d.uno(row.id)!.eps.sort(), ["1x1", "1x2"]);
  assert.equal(await j.aplicar(serie(["1x1", "1x2"], true), 0), "actualizado");
  assert.equal(d.uno(row.id)!.estado, "visto");
});

test("la clave va por la cabecera oficial y por la antigua, sin comillas que la rompan", () => {
  const h = j.cabecerasJf('ab"c');
  assert.equal(h["X-Emby-Token"], 'ab"c');
  assert.match(h.Authorization, /^MediaBrowser .*Token="abc"$/);
});

test("lo que está a medias: un punto por título, el más reciente, y sin especiales", () => {
  const ud = (min: number, fecha: string) => ({ PlaybackPositionTicks: min * 60 * 10_000_000, LastPlayedDate: fecha });
  const p = j.puntosDe([
    { Type: "Episode", SeriesId: "s", ParentIndexNumber: 2, IndexNumber: 4, RunTimeTicks: 27_000_000_000, UserData: ud(5, "2026-12-01T00:00:00Z") },
    { Type: "Episode", SeriesId: "s", ParentIndexNumber: 2, IndexNumber: 5, RunTimeTicks: 27_000_000_000, UserData: ud(23, "2026-12-20T00:00:00Z") },
    { Type: "Episode", SeriesId: "s", ParentIndexNumber: 0, IndexNumber: 1, RunTimeTicks: 27_000_000_000, UserData: ud(1, "2026-12-22T00:00:00Z") },
    { Type: "Movie", ProviderIds: { Tmdb: "77" }, RunTimeTicks: 60_000_000_000, UserData: ud(10, "2026-12-02T00:00:00Z") },
    { Type: "Movie", ProviderIds: {}, RunTimeTicks: 60_000_000_000, UserData: ud(10, "2026-12-02T00:00:00Z") },
  ], new Map([["s", 123]]));
  assert.deepEqual(Object.keys(p).sort(), ["movie:77", "tv:123"]);
  assert.equal(p["tv:123"].ep, "2x5");
  assert.equal(p["tv:123"].pos, 23 * 60);
  assert.equal(p["movie:77"].dur, 6000);
});
