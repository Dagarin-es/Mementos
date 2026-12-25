// Trakt: plan de importación (visto, notas y pendientes) y qué se manda al cambiar una ficha.
import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

process.env.DATA_DIR = mkdtempSync(join(tmpdir(), "mementos-trakt-"));
await import("./db.js");
const t = await import("./trakt.js");
const d = await import("./diario.js");

const vacio = { vistasPelis: [], vistasSeries: [], notasPelis: [], notasSeries: [], pendPelis: [], pendSeries: [] };

test("la aplicación y el token no salen en claro y se puede desconectar", async () => {
  assert.deepEqual(t.estado(), { tieneApp: false, conectado: false, usuario: "", ultima: 0, envio: "" });
  t.guardarApp(" id1 ", " sec1 ");
  assert.equal(t.estado().tieneApp, true);
  t.guardarApp("", "");
  assert.equal(t.estado().tieneApp, false);
});

test("cabeceras de Trakt", () => {
  const h = t.cabeceras("ID", "TOK");
  assert.equal(h["trakt-api-version"], "2");
  assert.equal(h["trakt-api-key"], "ID");
  assert.equal(h.Authorization, "Bearer TOK");
});

test("plan: película vista con nota y fecha, serie a medias, pendiente y títulos sin id de TMDB", () => {
  const { plan, sinId } = t.planDe({
    ...vacio,
    vistasPelis: [{ last_watched_at: "2024-03-05T20:00:00.000Z", movie: { title: "Heat", year: 1995, ids: { tmdb: 949 } } }, { movie: { title: "Sin id", year: 2000, ids: {} } }],
    notasPelis: [{ rating: 9, rated_at: "2024-03-06T00:00:00.000Z", movie: { title: "Heat", year: 1995, ids: { tmdb: 949 } } }, { rating: 7, rated_at: "2023-01-01T00:00:00.000Z", movie: { title: "Solo nota", year: 2001, ids: { tmdb: 55 } } }],
    vistasSeries: [{ last_watched_at: "2024-05-01T10:00:00.000Z", show: { title: "Dark", year: 2017, ids: { tmdb: 70523 } },
      seasons: [{ number: 0, episodes: [{ number: 1, last_watched_at: "2024-01-01T00:00:00.000Z" }] }, { number: 1, episodes: [{ number: 1, last_watched_at: "2024-04-01T10:00:00.000Z" }, { number: 2, last_watched_at: "2024-04-02T10:00:00.000Z" }] }] }],
    pendPelis: [{ movie: { title: "Futura", year: 2026, ids: { tmdb: 1 } } }],
  });
  assert.equal(sinId, 1);
  const heat = plan.find((p) => p.tmdbId === 949)!;
  assert.deepEqual([heat.estado, heat.nota, heat.visto_en], ["visto", 9, Date.parse("2024-03-05T20:00:00.000Z")]);
  const solo = plan.find((p) => p.tmdbId === 55)!;
  assert.deepEqual([solo.estado, solo.visto_en], ["visto", Date.parse("2023-01-01T00:00:00.000Z")]);
  const dark = plan.find((p) => p.tmdbId === 70523)!;
  assert.deepEqual(dark.eps, ["1x1", "1x2"]);
  assert.equal(dark.eps_fechas["1x2"], Date.parse("2024-04-02T10:00:00.000Z"));
  assert.equal(plan.find((p) => p.tmdbId === 1)!.estado, "pendiente");
});

test("aplicar: crea lo nuevo y, si ya existe, no pisa tu nota y rellena lo que falta", async () => {
  const [heat, solo] = [{ tipo: "movie" as const, tmdbId: 949, titulo: "Heat", anio: 1995, estado: "visto" as const, nota: 9, visto_en: 1000, eps: [], eps_fechas: {}, completa: false },
    { tipo: "tv" as const, tmdbId: 5, titulo: "Serie", anio: 2020, estado: "viendo" as const, nota: 0, visto_en: 0, eps: ["1x1"], eps_fechas: { "1x1": 2000 }, completa: false }];
  assert.equal(await t.aplicar(heat), "nuevo");
  assert.equal(await t.aplicar(heat), "igual");
  const h = d.lista("movie").find((x) => x.tmdb_id === 949)!;
  assert.deepEqual([h.estado, h.nota, h.visto_en], ["visto", 9, 1000]);
  d.cambiar(h.id, { nota: 5 });
  assert.equal(await t.aplicar({ ...heat, nota: 10 }), "igual");
  assert.equal(d.uno(h.id)!.nota, 5);
  assert.equal(await t.aplicar(solo), "nuevo");
  assert.equal(await t.aplicar({ ...solo, eps: ["1x1", "1x2"], eps_fechas: { "1x1": 2000, "1x2": 3000 } }), "actualizado");
  assert.deepEqual(d.lista("tv").find((x) => x.tmdb_id === 5)!.eps, ["1x1", "1x2"]);
});

test("qué se manda a Trakt: película vista, capítulos nuevos con fecha y nota", () => {
  const peli = d.crear({ tipo: "movie", tmdb_id: 300, titulo: "P" });
  const vista = d.cambiar(peli.id, { estado: "visto", visto_en: Date.parse("2025-01-02T03:04:05.000Z"), nota: 8 });
  const c = t.cargas(peli, vista);
  assert.equal(c[0].ruta, "/sync/history");
  assert.deepEqual((c[0].cuerpo as any).movies[0], { ids: { tmdb: 300 }, watched_at: "2025-01-02T03:04:05.000Z" });
  assert.equal(c[1].ruta, "/sync/ratings");
  assert.equal((c[1].cuerpo as any).movies[0].rating, 8);
  const serie = d.crear({ tipo: "tv", tmdb_id: 301, titulo: "S", total_eps: 5 });
  const con = d.cambiar(serie.id, { eps: ["2x3"], eps_fechas: { "2x3": Date.parse("2025-02-02T00:00:00.000Z") } });
  const cs = t.cargas(serie, con);
  assert.deepEqual((cs[0].cuerpo as any).shows[0].seasons, [{ number: 2, episodes: [{ number: 3, watched_at: "2025-02-02T00:00:00.000Z" }] }]);
  assert.equal(t.cargas(con, con).length, 0);
  const sinNota = d.cambiar(peli.id, { nota: 0 });
  assert.equal(t.cargas(vista, sinNota)[0].ruta, "/sync/ratings/remove");
  assert.deepEqual(t.cargas(undefined, { ...vista, tmdb_id: 0 }), []);
});

test("sin Client Secret (apps nuevas): código con PKCE, sondeo con verificador y sin secreto", async () => {
  t.guardarApp("ID", "");
  assert.equal(t.estado().tieneApp, true);
  const llamadas: { ruta: string; cuerpo: any }[] = [];
  const real = globalThis.fetch;
  globalThis.fetch = (async (u: any, o: any) => {
    const cuerpo = JSON.parse(o.body); llamadas.push({ ruta: String(u), cuerpo });
    if (String(u).endsWith("/device/code")) return new Response(JSON.stringify({ device_code: "DC", user_code: "UC", verification_url: "https://trakt.tv/activate", interval: 5, expires_in: 600 }));
    return new Response("{}", { status: 400 });
  }) as typeof fetch;
  try {
    await t.pedirCodigo();
    assert.equal(llamadas[0].cuerpo.code_challenge_method, "S256");
    assert.ok(llamadas[0].cuerpo.code_challenge.length >= 43);
    assert.equal((await t.sondear("DC")).estado, "pendiente");
    assert.ok(llamadas[1].cuerpo.code_verifier.length >= 43);
    assert.equal(llamadas[1].cuerpo.client_secret, undefined);
  } finally { globalThis.fetch = real; t.guardarApp("", ""); }
});

test("serie completa según Trakt (aired_episodes) queda vista con la fecha del último capítulo, aunque TMDB cuente más", async () => {
  const { plan } = t.planDe({ ...vacio, vistasSeries: [{ last_watched_at: "2024-06-01T00:00:00.000Z", show: { title: "Fin", year: 2019, ids: { tmdb: 900 }, aired_episodes: 2 },
    seasons: [{ number: 1, episodes: [{ number: 1, last_watched_at: "2024-05-01T10:00:00.000Z" }, { number: 2, last_watched_at: "2024-05-02T10:00:00.000Z" }] }] },
    { show: { title: "A medias", year: 2019, ids: { tmdb: 901 }, aired_episodes: 8 }, seasons: [{ number: 1, episodes: [{ number: 1, last_watched_at: "2024-05-01T10:00:00.000Z" }] }] }] });
  const fin = plan.find((p) => p.tmdbId === 900)!;
  assert.deepEqual([fin.completa, fin.estado, fin.visto_en], [true, "visto", Date.parse("2024-05-02T10:00:00.000Z")]);
  assert.equal(plan.find((p) => p.tmdbId === 901)!.estado, "viendo");
  // nueva
  assert.equal(await t.aplicar({ ...fin, estado: "visto" }), "nuevo");
  const a = d.lista("tv").find((x) => x.tmdb_id === 900)!;
  assert.deepEqual([a.estado, a.visto_en], ["visto", fin.visto_en]);
  // ya existía como «viendo» (importación antigua): se corrige
  d.cambiar(a.id, { estado: "viendo" });
  assert.equal(await t.aplicar(fin), "actualizado");
  const b = d.uno(a.id)!;
  assert.deepEqual([b.estado, b.visto_en], ["visto", fin.visto_en]);
});

test("dejada: Trakt la marca como dropped → pasa a «dejada» con la fecha del último capítulo; una vista no se toca; al dejarla se oculta en Trakt y no queda pendiente", async () => {
  const caps = { seasons: [{ number: 1, episodes: [{ number: 1, last_watched_at: "2024-03-01T10:00:00.000Z" }, { number: 2, last_watched_at: "2024-03-05T10:00:00.000Z" }] }] };
  const { plan } = t.planDe({ ...vacio,
    vistasSeries: [{ show: { title: "Dejada", year: 2020, ids: { tmdb: 950 }, aired_episodes: 10 }, ...caps }, { show: { title: "Normal", year: 2020, ids: { tmdb: 951 }, aired_episodes: 10 }, ...caps }],
    dejadas: [{ type: "show", show: { title: "Dejada", year: 2020, ids: { tmdb: 950 } } }] });
  const dej = plan.find((p) => p.tmdbId === 950)!;
  assert.equal(dej.dejada, true);
  assert.equal(plan.find((p) => p.tmdbId === 951)!.dejada, undefined);
  assert.equal(await t.aplicar(dej), "nuevo");
  const a = d.lista("tv").find((x) => x.tmdb_id === 950)!;
  assert.deepEqual([a.estado, a.visto_en, a.eps.length], ["dejada", Date.parse("2024-03-05T10:00:00.000Z"), 2]);
  // Trakt nunca la pone pendiente ni viendo: sigue dejada al volver a sincronizar
  assert.equal(await t.aplicar(dej), "igual");
  assert.equal(d.uno(a.id)!.estado, "dejada");
  // marcar un capítulo más no la saca de «dejada»
  const mas = d.cambiar(a.id, { eps: [...a.eps, "1x3"], eps_fechas: { ...a.eps_fechas, "1x3": Date.parse("2024-03-09T10:00:00.000Z") }, total_eps: 10 });
  assert.deepEqual([mas.estado, mas.visto_en], ["dejada", Date.parse("2024-03-09T10:00:00.000Z")]);
  // a Trakt: ocultar (dropped) al dejarla y quitarlo al volver a verla; los capítulos vistos no se tocan
  const viendo = d.cambiar(a.id, { estado: "viendo" });
  const antesDej = d.cambiar(a.id, { estado: "dejada" });
  const c1 = t.cargas(viendo, antesDej);
  assert.equal(c1.length, 1);
  assert.equal(c1[0].ruta, "/users/hidden/dropped");
  const c2 = t.cargas(antesDej, d.cambiar(a.id, { estado: "viendo" }));
  assert.equal(c2.some((c) => c.ruta === "/users/hidden/dropped/remove"), true);
});
