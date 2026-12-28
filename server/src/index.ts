// Servidor de Mementos: API + la web compilada. Puerto interno 3000 (Docker lo publica en el que elijas).
import Fastify, { type FastifyReply, type FastifyRequest } from "fastify";
import cookie from "@fastify/cookie";
import fstatic from "@fastify/static";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { db } from "./db.js";
import { APP_VERSION } from "./net.js";
import * as auth from "./auth.js";
import * as store from "./store.js";
import { parseOpml, writeOpml } from "./opml.js";
import { buscar } from "./buscar.js";
import * as musica from "./musica.js";
import * as spotify from "./spotify.js";
import * as navidrome from "./navidrome.js";
import * as letras from "./letras.js";
import * as diario from "./diario.js";
import * as copiaauto from "./copiaauto.js";
import * as exportar from "./exportar.js";
import * as trakt from "./trakt.js";
import * as jellyfin from "./jellyfin.js";
import * as libros from "./libros.js";
import * as mementos from "./mementos.js";
import * as notas from "./notas.js";
import * as sync from "./sync.js";
import * as cola from "./cola.js";

const PORT = Number(process.env.PORT ?? 3000);
const COOKIE = "mementos_sesion";
const WEB_DIR = fileURLToPath(new URL("../../web/dist/", import.meta.url));

const imagenApuntada = (u: string) => /^https?:\/\//.test(u) && !!db.prepare(
  "SELECT 1 FROM podcasts WHERE image_url = ?1 UNION SELECT 1 FROM episodes WHERE image_url = ?1 UNION SELECT 1 FROM media_items WHERE poster = ?1 LIMIT 1").get(u);
const app = Fastify({ logger: { level: process.env.LOG_LEVEL ?? "info" }, trustProxy: true, bodyLimit: 10 * 1024 * 1024 });
await app.register(cookie);

app.addHook("onSend", async (_req, reply) => {
  reply.header("X-Content-Type-Options", "nosniff");
  reply.header("Referrer-Policy", "no-referrer");
  reply.header("X-Frame-Options", "DENY");
  reply.header(
    "Content-Security-Policy",
    "default-src 'self'; script-src 'self' 'wasm-unsafe-eval'; worker-src 'self' blob:; img-src * data: blob:; media-src * blob:; style-src 'self' 'unsafe-inline'; " +
      "connect-src 'self' data: https://es.wikipedia.org; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'",
  );
});

declare module "fastify" {
  interface FastifyRequest { user?: { id: number; name: string } }
}

class HttpError extends Error {
  constructor(public status: number, message: string) { super(message); }
}
app.setErrorHandler((err: Error & { statusCode?: number; status?: number }, _req, reply) => {
  const status = err instanceof HttpError ? err.status : err.statusCode ?? 500;
  if (status >= 500) app.log.error(err);
  reply.status(status).send({ error: status >= 500 && !(err instanceof HttpError) ? err.message || "Error interno" : err.message });
});

const id = (req: FastifyRequest) => {
  const n = Number((req.params as { id: string }).id);
  if (!Number.isInteger(n) || n <= 0) throw new HttpError(400, "Identificador no válido");
  return n;
};
const body = <T>(req: FastifyRequest) => (req.body ?? {}) as T;
const str = (v: unknown, what: string, max = 2000) => {
  if (typeof v !== "string" || !v.trim()) throw new HttpError(400, `Falta ${what}`);
  if (v.length > max) throw new HttpError(400, `${what} es demasiado largo`);
  return v.trim();
};

// ---------- Público ----------
app.get("/api/version", async () => ({ version: APP_VERSION, usuarios: auth.userCount() > 0 }));

app.post("/api/login", async (req, reply) => {
  if (auth.loginBlocked(req.ip)) throw new HttpError(429, "Demasiados intentos. Espera unos minutos.");
  const b = body<{ usuario?: string; clave?: string }>(req);
  const token = auth.login(str(b.usuario, "el usuario", 100), str(b.clave, "la contraseña", 200));
  if (!token) {
    auth.loginFailed(req.ip);
    throw new HttpError(401, "Usuario o contraseña incorrectos");
  }
  reply.setCookie(COOKIE, token, {
    path: "/", httpOnly: true, sameSite: "lax", secure: req.protocol === "https", maxAge: 90 * 86400,
  });
  return { ok: true };
});

app.post("/api/logout", async (req, reply) => {
  auth.logout(req.cookies[COOKIE]);
  reply.clearCookie(COOKIE, { path: "/" });
  return { ok: true };
});

// ---------- Con sesión ----------
app.addHook("preHandler", async (req: FastifyRequest, reply: FastifyReply) => {
  const url = req.url.split("?")[0];
  if (!url.startsWith("/api/") || url === "/api/version" || url === "/api/login" || url === "/api/logout") return;
  const user = auth.sessionUser(req.cookies[COOKIE]);
  if (!user) return reply.status(401).send({ error: "Inicia sesión" });
  // Contra peticiones cruzadas: las que cambian algo deben venir como JSON (o texto, para el OPML) desde esta web.
  if (req.method !== "GET" && req.method !== "HEAD") {
    const ct = String(req.headers["content-type"] ?? "");
    if (req.headers["x-mementos"] !== "1") return reply.status(403).send({ error: "Petición no permitida" });
    const portada = req.method === "PUT" && /^\/api\/portadas\//.test(req.url) && /^image\/(jpeg|png)/.test(ct); // las sube la app
    const zipSpotify = url === "/api/spotify/importar" && ct.startsWith("application/zip");
    const caratula = req.method === "POST" && url.startsWith("/api/musica/caratula/") && /^image\/(jpeg|png)/.test(ct);
    if (req.body !== undefined && !portada && !zipSpotify && !caratula && !ct.startsWith("application/json")) return reply.status(415).send({ error: "Formato no admitido" });
  }
  req.user = user;
});

app.get("/api/sesion", async (req) => ({ usuario: req.user!.name, version: APP_VERSION }));

app.post("/api/clave", async (req) => {
  const b = body<{ actual?: string; nueva?: string }>(req);
  const nueva = str(b.nueva, "la contraseña nueva", 200);
  if (nueva.length < 8) throw new HttpError(400, "La contraseña nueva debe tener al menos 8 caracteres");
  if (!auth.login(req.user!.name, str(b.actual, "la contraseña actual", 200))) throw new HttpError(400, "La contraseña actual no es correcta");
  auth.setUser(req.user!.name, nueva);
  return { ok: true };
});

app.get("/api/podcasts", async (req) => {
  const lista = Number((req.query as { lista?: string }).lista ?? 0);
  return store.listPodcasts(lista > 0 ? lista : undefined);
});
app.get("/api/buscar", async (req) => {
  const q = str((req.query as { q?: string }).q, "lo que buscar", 200);
  try {
    return await buscar(q);
  } catch (e) {
    throw new HttpError(502, `No se pudo buscar: ${(e as Error).message}`);
  }
});
app.post("/api/podcasts", async (req) => {
  const url = str(body<{ url?: string }>(req).url, "la dirección del feed");
  try {
    return await store.addPodcast(url);
  } catch (e) {
    throw new HttpError(400, `No se pudo añadir: ${(e as Error).message}`);
  }
});
app.get("/api/podcasts/:id", async (req) => {
  const p = store.getPodcast(id(req));
  if (!p) throw new HttpError(404, "No existe ese podcast");
  return { ...p, ...store.notaMedia(p.id), listas: store.lists().filter((l) => l.podcasts.includes(p.id)).map((l) => l.id) };
});
app.delete("/api/podcasts/:id", async (req) => {
  store.deletePodcast(id(req));
  return { ok: true };
});
app.post("/api/podcasts/:id/refrescar", async (req) => {
  try {
    await store.refreshPodcast(id(req));
  } catch (e) {
    throw new HttpError(502, `No se pudo actualizar: ${(e as Error).message}`);
  }
  return { ok: true };
});
app.put("/api/podcasts/:id/listas", async (req) => {
  const ids = body<{ listas?: unknown }>(req).listas;
  if (!Array.isArray(ids)) throw new HttpError(400, "Faltan las listas");
  store.setPodcastLists(id(req), ids.map(Number).filter(Number.isInteger));
  return { ok: true };
});
app.get("/api/podcasts/:id/episodios", async (req) => store.episodes(id(req)));
app.patch("/api/podcasts/:id", async (req) => {
  const b = body<{ novedades?: unknown }>(req);
  if (typeof b.novedades !== "boolean") throw new HttpError(400, "Falta «novedades»");
  store.setInNews(id(req), b.novedades);
  return { ok: true };
});
app.post("/api/podcasts/:id/escuchado", async (req) => {
  store.markPodcastPlayed(id(req));
  return { ok: true };
});

// Novedades y contadores
const listaQ = (req: FastifyRequest) => {
  const n = Number((req.query as { lista?: string }).lista ?? 0);
  return n > 0 ? n : undefined;
};
app.get("/api/novedades", async (req) => store.news(listaQ(req)));
app.post("/api/novedades/vaciar", async (req) => {
  store.dismissAllNew(listaQ(req));
  return { ok: true };
});
app.get("/api/contadores", async () => store.counters());
app.delete("/api/episodios/:id/novedad", async (req) => {
  store.dismissNew(id(req));
  return { ok: true };
});
app.post("/api/refrescar", async () => ({ fallidos: await store.refreshAll() }));

app.get("/api/corazones", async () => store.likedEpisodes());
app.put("/api/episodios/:id/corazon", async (req) => {
  store.setLiked(id(req), body<{ si?: boolean }>(req).si !== false);
  return { ok: true };
});
app.put("/api/episodios/:id/nota", async (req) => {
  try { store.setRating(id(req), store.notaValida(body<{ nota?: number }>(req).nota)); } catch (e) { throw new HttpError(400, (e as Error).message); }
  return { ok: true };
});
app.get("/api/continuar", async () => store.inProgress());
app.get("/api/episodios/:id", async (req) => {
  const e = store.getEpisode(id(req));
  if (!e) throw new HttpError(404, "No existe ese episodio");
  return e;
});
app.get("/api/episodios/:id/capitulos", async (req) => {
  try {
    return await store.chapters(id(req));
  } catch {
    return [];
  }
});
app.post("/api/episodios/:id/ocultar-continuar", async (req) => { store.ocultarDeContinuar(id(req)); return { ok: true }; });
app.put("/api/episodios/:id/progreso", async (req) => {
  const b = body<{ posicion_ms?: number; escuchado?: boolean; escuchado_ms?: number; terminado?: boolean }>(req);
  const pos = Number(b.posicion_ms ?? 0);
  if (!Number.isFinite(pos)) throw new HttpError(400, "Posición no válida");
  // Estadísticas: tiempo escuchado desde el último guardado (como mucho 5 min por llamada) y si llegó al final
  const ms = Number(b.escuchado_ms ?? 0);
  if (Number.isFinite(ms) && ms > 0) store.addListening(id(req), Math.min(ms, 300_000));
  if (b.terminado === true) store.addCompletion(id(req));
  store.setProgress(id(req), pos, typeof b.escuchado === "boolean" ? b.escuchado : undefined, b.terminado === true);
  return { ok: true };
});
app.get("/api/episodios/:id/info", async (req) => {
  const e = store.info(id(req));
  if (!e) throw new HttpError(404, "No existe ese episodio");
  return e;
});
app.get("/api/podcasts/:id/info", async (req) => {
  const p = store.podcastInfo(id(req));
  if (!p) throw new HttpError(404, "No existe ese podcast");
  return p;
});
app.get("/api/episodios/:id/transcripcion", async (req) => {
  try {
    return (await store.transcript(id(req))) ?? [];
  } catch {
    return [];
  }
});
app.get("/api/portadas/:f", async (req, reply) => {
  const f = String((req.params as { f: string }).f);
  if (!/^[a-f0-9]{20}\.(jpg|png)$/.test(f)) throw new HttpError(404, "No existe");
  const ruta = join(libros.CARPETA_PORTADAS, f);
  if (!existsSync(ruta)) throw new HttpError(404, "No existe");
  return reply.header("Cache-Control", "private, max-age=604800").type(f.endsWith(".png") ? "image/png" : "image/jpeg").send(readFileSync(ruta));
});
/** Carátulas de fuera, servidas desde aquí para poder meterlas en la imagen que se comparte. Solo las que ya están apuntadas. */
app.get("/api/imagen", async (req, reply) => {
  const u = String((req.query as { u?: string }).u ?? "");
  if (!imagenApuntada(u) && !/^https:\/\/is\d-ssl\.mzstatic\.com\/image\//.test(u)) throw new HttpError(404, "No existe");
  const r = await fetch(u, { signal: AbortSignal.timeout(10_000) });
  const tipo = r.headers.get("content-type") ?? "";
  if (!r.ok || !/^image\/(jpeg|png|webp|gif)/.test(tipo) || Number(r.headers.get("content-length") ?? 0) > 8_000_000) throw new HttpError(404, "No existe");
  const datos = Buffer.from(await r.arrayBuffer());
  if (datos.length > 8_000_000) throw new HttpError(404, "No existe");
  return reply.header("Cache-Control", "private, max-age=604800").type(tipo).send(datos);
});
/** La app sube las portadas que ha bajado de Calibre-Web, con el mismo nombre que usaría el servidor. */
const NOMBRE_PORTADA = /^[a-f0-9]{20}\.(jpg|png)$/;
app.post("/api/portadas/faltan", async (req) => {
  const l = (body<{ nombres?: unknown }>(req).nombres ?? []) as unknown[];
  return { faltan: (Array.isArray(l) ? l : []).map(String).filter((n) => NOMBRE_PORTADA.test(n) && !existsSync(join(libros.CARPETA_PORTADAS, n))) };
});
app.put("/api/portadas/:f", async (req) => {
  const f = String((req.params as { f: string }).f);
  const datos = req.body as Buffer;
  if (!NOMBRE_PORTADA.test(f) || !Buffer.isBuffer(datos) || datos.length < 100 || !(datos.subarray(0, 2).equals(Buffer.from([0xff, 0xd8])) || datos.subarray(1, 4).toString() === "PNG"))
    throw new HttpError(400, "No es una imagen");
  mkdirSync(libros.CARPETA_PORTADAS, { recursive: true });
  writeFileSync(join(libros.CARPETA_PORTADAS, f), datos);
  return { ok: true };
});

// Claves de consulta (TMDB y Google Books): viajan entre la app y la web. Las contraseñas, no. No van en la copia.
app.get("/api/claves", async (_req, reply) => { reply.header("Cache-Control", "no-store"); return { tmdb: diario.clave(), gbooks: libros.claveGoogle() }; });
app.put("/api/claves", async (req) => {
  const b = body<{ tmdb?: unknown; gbooks?: unknown }>(req);
  if (typeof b.tmdb === "string" && b.tmdb.trim()) diario.guardarClave(b.tmdb);
  if (typeof b.gbooks === "string" && b.gbooks.trim()) libros.guardarClaveGoogle(b.gbooks);
  return { ok: true };
});
app.get("/api/copia", async (_req, reply) => {
  reply.header("Content-Disposition", `attachment; filename="mementos-copia-${new Date().toISOString().slice(0, 10)}.json"`);
  return store.exportBackup();
});
app.post("/api/copia", async (req) => {
  try {
    return await store.importBackup(body<Record<string, unknown>>(req));
  } catch (e) {
    throw new HttpError(400, (e as Error).message);
  }
});
// La cola de podcasts: manda la suya y recibe la que queda (la del último cambio).
app.post("/api/cola", async (req, reply) => { reply.header("Cache-Control", "no-store"); return cola.poner(body<{ at?: number; items?: unknown }>(req)); });
app.post("/api/cola/musica", async (req, reply) => { reply.header("Cache-Control", "no-store"); return cola.ponerMusica(body<{ at?: number; canciones?: unknown; idx?: number; pos?: number }>(req)); });
app.post("/api/sync", { bodyLimit: 40 * 1024 * 1024 }, async (req) => {
  try {
    return await sync.sincronizar(body<sync.Peticion>(req));
  } catch (e) {
    throw new HttpError(400, (e as Error).message);
  }
});
app.get("/api/mementos/datos", async (req) => {
  const q = req.query as Record<string, string>;
  return mementos.datos(Number(q.desde) || 0, Number(q.hasta) || Date.now() + 86_400_000);
});
app.get("/api/estadisticas", async () => store.stats());

// ---------- Música (servidor Subsonic / OpenSubsonic): configuración y prueba ----------
// ---------- Series y películas (diario + TMDB) ----------
const tipoDe = (v: unknown): diario.Tipo => { if (v === "tv" || v === "movie") return v; throw new HttpError(400, "El tipo debe ser tv o movie"); };
const envolver = async <T>(f: () => T | Promise<T>): Promise<T> => { try { return await f(); } catch (e) { throw new HttpError(400, (e as Error).message); } };
app.get("/api/tmdb", async () => ({ tieneClave: diario.tieneClave() }));
app.put("/api/tmdb", async (req) => {
  const b = (req.body ?? {}) as Record<string, unknown>;
  diario.guardarClave(typeof b.clave === "string" ? b.clave : "");
  return { tieneClave: diario.tieneClave() };
});
app.get("/api/tmdb/buscar", async (req) => {
  const q = req.query as Record<string, string>;
  return envolver(() => diario.buscar(q.q ?? "", tipoDe(q.tipo)));
});
app.get("/api/diario/info-series", async () => envolver(() => diario.infoSeries(diario.lista("tv").filter((x) => x.tmdb_id > 0).map((x) => x.tmdb_id))));
app.get("/api/tmdb/:tipo/:id", async (req) => {
  const p = req.params as Record<string, string>;
  return envolver(() => diario.detalle(tipoDe(p.tipo), Number(p.id)));
});
app.get("/api/tmdb/tv/:id/temporada/:n/info", async (req) => {
  const p = req.params as { id: string; n: string };
  return envolver(() => diario.infoTemporada(Number(p.id), Number(p.n)));
});
app.get("/api/tmdb/tv/:id/temporada/:n", async (req) => {
  const p = req.params as Record<string, string>;
  return envolver(() => diario.temporada(Number(p.id), Number(p.n)));
});
app.get("/api/buscar-local", async (req) => {
  const q = String(((req.query ?? {}) as Record<string, string>).q ?? "").trim();
  if (q.length < 2) return { podcasts: [], episodios: [] };
  const like = `%${q.replace(/[%_\\]/g, (c) => "\\" + c)}%`;
  return {
    podcasts: db.prepare("SELECT id, title, image_url FROM podcasts WHERE title LIKE ? ESCAPE '\\' OR author LIKE ? ESCAPE '\\' ORDER BY title LIMIT 30").all(like, like),
    episodios: db.prepare(`SELECT e.id, e.podcast_id, e.title, p.title AS podcast, COALESCE(e.image_url, p.image_url) AS image_url FROM episodes e
      JOIN podcasts p ON p.id = e.podcast_id WHERE e.title LIKE ? ESCAPE '\\' ORDER BY e.pub_date DESC LIMIT 40`).all(like),
  };
});
// ---------- Libros (0.22): búsqueda en castellano e importación desde Calibre-Web ----------
app.get("/api/libros/buscar", async (req) => envolver(() => libros.buscar(String(((req.query ?? {}) as Record<string, unknown>).q ?? ""))));
app.get("/api/fuera/discos", async (req) => envolver(() => libros.buscarDiscos(String(((req.query ?? {}) as Record<string, unknown>).q ?? ""))));
app.get("/api/libros/google", async () => ({ tieneClave: libros.claveGoogle() !== "" }));
app.put("/api/libros/google", async (req) => { libros.guardarClaveGoogle(String(((req.body ?? {}) as Record<string, unknown>).clave ?? "")); return { tieneClave: libros.claveGoogle() !== "" }; });
app.get("/api/libros/calibre", async () => ({ ...libros.ajustesCalibre(), auto: libros.autoDias() }));
app.put("/api/libros/calibre", async (req) => {
  const b = (req.body ?? {}) as Record<string, unknown>;
  libros.guardarCalibre(b);
  if (b.auto !== undefined) libros.guardarAuto(Number(b.auto));
  return { ...libros.ajustesCalibre(), auto: libros.autoDias() };
});
app.post("/api/libros/calibre/importar", async (req) => envolver(() => libros.importarCalibre((((req.body ?? {}) as Record<string, unknown>).origen as "casa" | "fuera" | undefined) ?? "auto")));
app.get("/api/diario/estrenos", async () => envolver(() => diario.estrenos()));
app.get("/api/tmdb/:tipo/:id/donde", async (req) => {
  const p = req.params as Record<string, string>;
  return envolver(() => diario.dondeVer(tipoDe(p.tipo), Number(p.id)));
});
app.get("/api/tmdb/tv/:id/temporada/:t/capitulo/:e", async (req) => {
  const p = req.params as Record<string, string>;
  return envolver(() => diario.capitulo(Number(p.id), Number(p.t), Number(p.e)));
});
// Lo escuchado (podcasts enteros y reproducciones de música con fecha) para el calendario
app.put("/api/notas/:dia", async (req) => envolver(async () => notas.poner((req.params as { dia: string }).dia, String(body<{ texto?: unknown }>(req).texto ?? ""))));
app.post("/api/notas", async (req, reply) => { reply.header("Cache-Control", "no-store"); return notas.unir(body<{ notas?: unknown }>(req).notas); });

app.get("/api/escuchas", async (req) => {
  const q = req.query as Record<string, string>;
  const desde = Number(q.desde) || 1; // todo: el historial importado puede tener muchos años
  const podcasts = db.prepare(`SELECT e.id, e.title AS titulo, p.title AS podcast, e.listened_at AS at, COALESCE(e.image_url, p.image_url) AS imagen
    FROM episodes e JOIN podcasts p ON p.id = e.podcast_id WHERE e.listened_at >= ? ORDER BY e.listened_at`).all(desde);
  const musica = db.prepare("SELECT CASE WHEN song_id LIKE 'nd:%' THEN substr(song_id, 4) ELSE song_id END AS id, title AS titulo, artist AS artista, album, at FROM music_listens WHERE at >= ? ORDER BY at").all(desde);
  return { podcasts, musica };
});
// Las carátulas de lo que sonó en un tramo (el mes que se ve en el calendario): { id de canción: dirección }
app.get("/api/escuchas/caratulas", async (req) => {
  const q = req.query as Record<string, string>;
  const musica = db.prepare("SELECT CASE WHEN song_id LIKE 'nd:%' THEN substr(song_id, 4) ELSE song_id END AS id, title AS titulo, artist AS artista, album FROM music_listens WHERE at >= ? AND at < ? ORDER BY at DESC")
    .all(Number(q.desde) || 0, Number(q.hasta) || 0) as { id: string; titulo: string; artista: string; album: string }[];
  return Object.fromEntries(await mementos.caratulas(musica).catch(() => new Map<string, string>()));
});
app.get("/api/copia/auto", async () => copiaauto.ajustes());
app.put("/api/copia/auto", async (req) => envolver(async () => copiaauto.guardar(body<Record<string, unknown>>(req))));
app.post("/api/copia/auto/ahora", async () => envolver(async () => ({ fichero: copiaauto.hacerCopia(), ...copiaauto.ajustes() })));
app.get("/api/diario", async (req) => diario.lista((req.query as Record<string, string>).tipo));
app.post("/api/diario", async (req) => envolver(() => diario.crear((req.body ?? {}) as Record<string, unknown>)));
app.put("/api/diario/:id", async (req) => envolver(() => {
  const id = Number((req.params as Record<string, string>).id);
  const antes = diario.uno(id);
  const ahora = diario.cambiar(id, (req.body ?? {}) as Record<string, unknown>);
  void trakt.empujar(antes, ahora); // a Trakt, si está conectado; sin esperar
  return ahora;
}));
// Trakt: la aplicación (Client ID + Secret), la conexión por código, traer lo ya visto
app.get("/api/trakt", async () => trakt.estado());
app.put("/api/trakt", async (req) => {
  const b = (req.body ?? {}) as Record<string, unknown>;
  trakt.guardarApp(typeof b.client_id === "string" ? b.client_id : "", typeof b.client_secret === "string" ? b.client_secret : "");
  return trakt.estado();
});
app.post("/api/trakt/codigo", async () => envolver(() => trakt.pedirCodigo()));
app.post("/api/trakt/sondear", async (req) => envolver(() => trakt.sondear(String(((req.body ?? {}) as Record<string, unknown>).device_code ?? ""))));
app.delete("/api/trakt/sesion", async () => { await trakt.desconectar(); return trakt.estado(); });
app.post("/api/trakt/traer", async () => trakt.traer());
app.get("/api/trakt/comprobar", async (req) => envolver(() => trakt.comprobarTitulo(String(((req.query ?? {}) as Record<string, unknown>).q ?? ""))));
app.get("/api/trakt/progreso", async () => trakt.verProgreso());

// Jellyfin (0.25): solo lectura. Direcciones, clave de API (cifrada), usuario, bibliotecas y sincronización.
app.get("/api/jellyfin", async () => jellyfin.estado());
app.put("/api/jellyfin", async (req) => jellyfin.guardar((req.body ?? {}) as Record<string, never>));
app.delete("/api/jellyfin/clave", async () => jellyfin.quitarClave());
app.get("/api/jellyfin/usuarios", async () => envolver(() => jellyfin.usuarios()));
app.get("/api/jellyfin/bibliotecas", async () => envolver(() => jellyfin.bibliotecas()));
app.get("/api/jellyfin/puntos", async () => jellyfin.puntos());
app.post("/api/jellyfin/traer", async () => jellyfin.traer());
app.get("/api/jellyfin/progreso", async () => jellyfin.verProgreso());
app.delete("/api/diario/:id", async (req) => { diario.borrar(Number((req.params as Record<string, string>).id)); return { ok: true }; });

app.get("/api/musica", async () => ({ ...musica.config(), tienePassword: musica.tienePassword() }));
app.put("/api/musica", async (req) => {
  const b = body<Record<string, unknown>>(req);
  const pass = typeof b.password === "string" && b.password.length <= 500 ? b.password : undefined;
  musica.guardar(musica.limpiar(b), pass);
  return { ...musica.config(), tienePassword: musica.tienePassword() };
});
app.post("/api/musica/probar", async (req) => {
  const b = body<Record<string, unknown>>(req);
  const cfg = musica.limpiar(b);
  if (!cfg.usuario || (!cfg.urlLocal && !cfg.urlExterna)) throw new HttpError(400, "Escribe al menos una dirección y el usuario");
  const pass = typeof b.password === "string" && b.password !== "" ? b.password : musica.password();
  return musica.probar(cfg, pass);
});

app.get("/api/musica/rest/:metodo", async (req, reply) => {
  const { metodo } = req.params as { metodo: string };
  if (!musica.METODOS_BIBLIOTECA.has(metodo)) throw new HttpError(404, "Método desconocido");
  try {
    const r = await musica.biblioteca(metodo, req.query as Record<string, unknown>, req.headers.range);
    // Subsonic contesta sus errores con 200 y texto: una portada así no se da por buena ni se guarda en el navegador
    if (metodo === "getCoverArt" && (r.status !== 200 || !r.headers["content-type"]?.startsWith("image/"))) {
      r.stream.resume();
      return reply.status(502).header("Cache-Control", "no-store").send({ error: "Portada no disponible" });
    }
    reply.code(r.status);
    for (const [k, v] of Object.entries(r.headers)) reply.header(k, v);
    reply.header("Cache-Control", metodo === "getCoverArt" ? "private, max-age=86400" : "no-store");
    return reply.send(r.stream);
  } catch (e) {
    throw new HttpError(502, (e as Error).message);
  }
});

// Historial antiguo de Spotify: primero se enseña qué trae el .zip; con ?confirmar=1 se importa
app.addContentTypeParser("application/zip", { parseAs: "buffer", bodyLimit: 120 * 1024 * 1024 }, (_req, b, done) => done(null, b));
app.post("/api/spotify/importar", { bodyLimit: 120 * 1024 * 1024 }, async (req) => {
  let l: spotify.Escucha[];
  try { l = spotify.leerHistorial(req.body as Buffer); } catch (e) { throw new HttpError(400, e instanceof SyntaxError ? "No se puede leer uno de los ficheros del .zip" : (e as Error).message); }
  if (!l.length) throw new HttpError(400, "No hay ninguna canción de 30 segundos o más");
  const antes = spotify.resumen().n;
  const nuevas = (req.query as { confirmar?: string }).confirmar === "1" ? spotify.guardar(l) : undefined;
  return { canciones: l.length, desde: l[0].at, hasta: l[l.length - 1].at, ya: antes, nuevas };
});
app.get("/api/spotify/resumen", async () => spotify.resumen());
app.get("/api/spotify/listens", async () => ({ listens: spotify.importadas() }));
app.post("/api/spotify/listens", { bodyLimit: 40 * 1024 * 1024 }, async (req) => {
  const l = (req.body as { listens?: spotify.Escucha[] })?.listens;
  return { nuevas: spotify.guardar(Array.isArray(l) ? l : []) };
});
// Historial antiguo de Navidrome: puede tardar, así que se lanza y se va preguntando cómo va
app.get("/api/navidrome/historial", async () => navidrome.leer());
app.post("/api/navidrome/historial", async () => { if (!navidrome.leer().enMarcha) void navidrome.importar(); return navidrome.leer(); });
app.post("/api/musica/escucha", async (req) => {
  const b = body<{ id?: string; title?: string; artist?: string; album?: string; ms?: number; reproduccion?: boolean }>(req);
  try {
    musica.apuntarEscucha({ id: String(b.id ?? ""), title: String(b.title ?? ""), artist: b.artist, album: b.album, ms: Number(b.ms) || 0, reproduccion: b.reproduccion === true });
  } catch (e) { throw new HttpError(400, (e as Error).message); }
  return { ok: true };
});
app.addContentTypeParser("image/jpeg", { parseAs: "buffer", bodyLimit: 2_100_000 }, (_req, b, done) => done(null, b));
app.addContentTypeParser("image/png", { parseAs: "buffer", bodyLimit: 2_100_000 }, (_req, b, done) => done(null, b));
app.post("/api/musica/caratula/:id", async (req) => {
  try { return await musica.subirCaratulaLista((req.params as { id: string }).id, req.body as Buffer); }
  catch (e) { throw new HttpError(400, (e as Error).message); }
});
app.get("/api/musica/letra", async (req) => {
  const q = req.query as Record<string, string | undefined>;
  if (!q.id) throw new HttpError(400, "Falta la canción");
  try {
    return await letras.letraDe({ id: q.id, titulo: q.titulo ?? "", artista: q.artista ?? "", album: q.album ?? "", segundos: Number(q.segundos) || 0 });
  } catch (e) { throw new HttpError(502, (e as Error).message); }
});
app.put("/api/musica/nota", async (req) => {
  const b = body<{ id?: string; nota?: number; titulo?: string; artista?: string; album?: string; albumId?: string | null; caratula?: string | null; segundos?: number }>(req);
  try { musica.guardarNota({ ...b, id: String(b.id ?? ""), nota: Number(b.nota) }); } catch (e) { throw new HttpError(400, (e as Error).message); }
  const navidrome = await musica.notaANavidromeEnviar(String(b.id), Number(b.nota));
  return { ok: true, navidrome };
});
app.get("/api/musica/notas", async (req) => {
  const min = Number((req.query as { min?: string }).min ?? 1);
  return musica.notasCanciones(Number.isFinite(min) ? min : 1);
});
app.get("/api/musica/estadisticas", async (req) => {
  const id = (req.query as { id?: string }).id;
  return id ? musica.estadisticaCancion(id) ?? null : musica.estadisticasMusica();
});

app.get("/api/listas", async () => store.lists());
app.post("/api/listas", async (req) => ({ id: store.createList(str(body<{ nombre?: string }>(req).nombre, "el nombre", 100)) }));
app.patch("/api/listas/:id", async (req) => {
  store.renameList(id(req), str(body<{ nombre?: string }>(req).nombre, "el nombre", 100));
  return { ok: true };
});
app.delete("/api/listas/:id", async (req) => {
  store.deleteList(id(req));
  return { ok: true };
});
app.put("/api/listas/:id/podcasts", async (req) => {
  const ids = body<{ podcasts?: unknown }>(req).podcasts;
  if (!Array.isArray(ids)) throw new HttpError(400, "Faltan los podcasts");
  store.setListPodcasts(id(req), ids.map(Number).filter(Number.isInteger));
  return { ok: true };
});

app.post("/api/opml", async (req) => {
  const b = body<{ texto?: string; lista?: string }>(req);
  let doc;
  try {
    doc = parseOpml(str(b.texto, "el fichero OPML", 10 * 1024 * 1024));
  } catch (e) {
    throw new HttpError(400, (e as Error).message);
  }
  if (!doc.feeds.length) throw new HttpError(400, "El OPML no trae ningún podcast");
  const added: number[] = [];
  const failed: { url: string; titulo: string | null; error: string }[] = [];
  await store.pool(doc.feeds, 4, async (f) => {
    try {
      added.push((await store.addPodcast(f.url)).id);
    } catch (e) {
      failed.push({ url: f.url, titulo: f.title, error: (e as Error).message });
    }
  });
  if (b.lista && b.lista.trim() && added.length) {
    store.addToList(store.createList(b.lista.trim().slice(0, 100)), added);
  }
  return { añadidos: added.length, fallidos: failed };
});
app.get("/api/opml", async (req, reply) => {
  const lista = Number((req.query as { lista?: string }).lista ?? 0);
  const l = lista > 0 ? store.lists().find((x) => x.id === lista) : undefined;
  const pods = store.listPodcasts(l?.id) as { title: string; feed_url: string }[];
  const name = l ? `Mementos - ${l.name}` : "Mementos";
  reply.header("Content-Type", "text/x-opml; charset=utf-8");
  reply.header("Content-Disposition", `attachment; filename="${name.replace(/[^\w\- ]/g, "_")}.opml"`);
  return writeOpml(name, pods, l ? [] : carpetasOpml());
});
const carpetasOpml = () => (store.lists() as { id: number; name: string }[]).map((x) => ({ nombre: x.name, podcasts: store.listPodcasts(x.id) as { title: string; feed_url: string }[] }));

// ---------- Exportar a otras aplicaciones ----------
async function subsonic(metodo: string, query: Record<string, unknown>): Promise<any> {
  const r = await musica.biblioteca(metodo, query, undefined, true);
  let t = "";
  for await (const c of r.stream) t += c;
  const j = JSON.parse(t)["subsonic-response"];
  if (j?.status !== "ok") throw new Error(j?.error?.message ?? "El servidor de música ha respondido con un error");
  return j;
}
async function listasDeMusica() {
  const l = ((await subsonic("getPlaylists", {})).playlists?.playlist ?? []) as any[];
  const out: { nombre: string; canciones: exportar.CancionLista[] }[] = [];
  for (const x of l) {
    const e = ((await subsonic("getPlaylist", { id: String(x.id) })).playlist?.entry ?? []) as any[];
    out.push({ nombre: String(x.name ?? "lista"), canciones: e.map((c) => ({ titulo: String(c.title ?? ""), artista: String(c.artist ?? ""), album: String(c.album ?? ""), segundos: Number(c.duration) || 0, ruta: String(c.path ?? ""), sufijo: String(c.suffix ?? "") })) });
  }
  return out;
}
function escuchasParaHoja(): exportar.Escucha[] {
  const pod = db.prepare(`SELECT c.at, p.title AS de, e.title AS titulo, e.duration_sec * 1000 AS ms FROM completions c JOIN episodes e ON e.id = c.episode_id JOIN podcasts p ON p.id = e.podcast_id`).all() as { at: number; de: string; titulo: string; ms: number }[];
  const mus = db.prepare("SELECT at, artist AS de, title AS titulo, album, ms FROM music_listens").all() as { at: number; de: string; titulo: string; album: string; ms: number }[];
  return [...pod.map((x) => ({ at: x.at, tipo: "podcast" as const, de: x.de, titulo: x.titulo, disco: "", minutos: Math.round((x.ms || 0) / 60_000) })),
    ...mus.map((x) => ({ at: x.at, tipo: "musica" as const, de: x.de, titulo: x.titulo, disco: x.album, minutos: Math.round((x.ms || 0) / 60_000) }))];
}
app.get("/api/exportar/:que", async (req, reply) => {
  const { que } = req.params as { que: string };
  const hoy = new Date().toISOString().slice(0, 10);
  const enviar = (nombre: string, tipo: string, cuerpo: string | Buffer) => {
    reply.header("Content-Type", tipo);
    reply.header("Content-Disposition", `attachment; filename="${nombre}"`);
    return cuerpo;
  };
  const items = () => [...diario.lista("tv"), ...diario.lista("movie"), ...diario.lista("book")];
  if (que === "letterboxd") return enviar(`mementos-letterboxd-${hoy}.csv`, "text/csv; charset=utf-8", exportar.letterboxd(items()));
  if (que === "trakt") return enviar(`mementos-trakt-${hoy}.csv`, "text/csv; charset=utf-8", exportar.trakt(items()));
  if (que === "goodreads") return enviar(`mementos-libros-goodreads-${hoy}.csv`, "text/csv; charset=utf-8", exportar.goodreads(items()));
  if (que === "csv") return enviar(`mementos-hojas-${hoy}.zip`, "application/zip", exportar.zip(exportar.hojas(items(), escuchasParaHoja())));
  if (que === "m3u") return envolver(async () => {
    const f = exportar.ficherosM3u(await listasDeMusica());
    if (!Object.keys(f).length) throw new Error("No hay ninguna lista de música");
    return enviar(`mementos-playlists-${hoy}.zip`, "application/zip", exportar.zip(f));
  });
  return reply.status(404).send({ error: "No existe" });
});
app.get("/api/exportar/trakt/estado", async () => trakt.verSubida());
app.post("/api/exportar/trakt", async () => envolver(async () => trakt.subirTodo()));

app.all("/api/*", async (_req, reply) => reply.status(404).send({ error: "No existe" }));

// ---------- Web ----------
if (existsSync(WEB_DIR)) {
  await app.register(fstatic, {
    root: WEB_DIR,
    setHeaders: (res, path) => {
      res.header("Cache-Control", path.includes("/assets/") ? "public, max-age=31536000, immutable" : "no-cache");
    },
  });
  app.setNotFoundHandler((req, reply) => {
    if (req.method === "GET" && !req.url.startsWith("/api/")) return reply.sendFile("index.html");
    reply.status(404).send({ error: "No existe" });
  });
}

// Refresco automático de feeds cada hora.
const HOURS = Number(process.env.REFRESCO_HORAS ?? 1);
if (HOURS > 0) {
  setInterval(() => {
    store.refreshAll().then(
      (f) => f.length && app.log.warn({ fallidos: f }, "Feeds que no se pudieron actualizar"),
      (e) => app.log.error(e),
    );
  }, HOURS * 3600_000).unref();
}

const close = async () => {
  await app.close();
  db.close();
  process.exit(0);
};
process.on("SIGTERM", close);
process.on("SIGINT", close);

await app.listen({ port: PORT, host: "0.0.0.0" });
trakt.iniciarAuto();
jellyfin.iniciarAuto();
libros.iniciarAuto();
copiaauto.iniciarAuto();
app.log.info(`Mementos ${APP_VERSION} escuchando en el puerto ${PORT}`);
