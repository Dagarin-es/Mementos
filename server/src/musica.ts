// Servidor de música (Subsonic / OpenSubsonic: Navidrome, Gonic…): configuración y prueba de conexión.
// La contraseña se guarda cifrada (AES-256-GCM) con una clave que se crea sola en DATA_DIR y no sale del servidor.
import { createCipheriv, createDecipheriv, createHash, randomBytes } from "node:crypto";
import { existsSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import http from "node:http";
import https from "node:https";
import { DATA_DIR, db } from "./db.js";

export const FORMATOS = ["original", "mp3", "opus", "aac"] as const;
export type Formato = (typeof FORMATOS)[number];
export const KBPS = [0, 96, 128, 192, 256, 320];
export const TIEMPOS = [10, 15, 30, 60];

export interface MusicaConfig {
  urlLocal: string;
  urlExterna: string;
  usuario: string;
  certPropio: boolean;
  timeoutSeg: number;
  scrobble: boolean;
  formatoWifi: Formato;
  kbpsWifi: number;
  formatoDatos: Formato;
  kbpsDatos: number;
}

export const CONFIG_INICIAL: MusicaConfig = {
  urlLocal: "", urlExterna: "", usuario: "", certPropio: false, timeoutSeg: 15, scrobble: true,
  formatoWifi: "original", kbpsWifi: 0, formatoDatos: "mp3", kbpsDatos: 128,
};

export interface ResultadoPing {
  etiqueta: string; url: string; ok: boolean; servidor?: string; versionApi?: string; versionServidor?: string;
  openSubsonic?: boolean; error?: string; ms: number;
}

// ---------- Subsonic ----------
export const VERSION_API = "1.16.1";

export const md5 = (s: string) => createHash("md5").update(s, "utf8").digest("hex");
export const token = (password: string, sal: string) => md5(password + sal);
export const sal = () => randomBytes(8).toString("hex");

/** Dirección limpia: con esquema, sin barra final y sin «/rest». Null si no es una dirección válida. */
export function normalizar(entrada: string): string | null {
  let u = entrada.trim();
  if (!u) return null;
  if (!/^https?:\/\//i.test(u)) u = `https://${u}`;
  u = u.replace(/\/+$/, "");
  if (/\/rest$/i.test(u)) u = u.slice(0, -5).replace(/\/+$/, "");
  try {
    const url = new URL(u);
    if (url.protocol !== "http:" && url.protocol !== "https:") return null;
    return url.toString().replace(/\/+$/, "");
  } catch {
    return null;
  }
}

export function urlLlamada(base: string, metodo: string, usuario: string, password: string, s = sal()): URL | null {
  const b = normalizar(base);
  if (!b) return null;
  const u = new URL(`${b}/rest/${metodo}.view`);
  u.searchParams.set("u", usuario);
  u.searchParams.set("t", token(password, s));
  u.searchParams.set("s", s);
  u.searchParams.set("v", VERSION_API);
  u.searchParams.set("c", "Mementos");
  u.searchParams.set("f", "json");
  return u;
}

export function leerPing(etiqueta: string, url: string, cuerpo: string, ms: number): ResultadoPing {
  try {
    const r = (JSON.parse(cuerpo) as { "subsonic-response": Record<string, unknown> })["subsonic-response"];
    if (r.status === "ok") {
      return {
        etiqueta, url, ok: true, ms,
        servidor: (r.type as string) || undefined, versionApi: (r.version as string) || undefined,
        versionServidor: (r.serverVersion as string) || undefined, openSubsonic: r.openSubsonic === true,
      };
    }
    const e = r.error as { code?: number; message?: string } | undefined;
    const error =
      e?.code === 40 || e?.code === 41 ? "usuario o contraseña incorrectos"
        : e?.code === 42 || e?.code === 43 ? "el servidor no admite este tipo de acceso"
          : e?.code === 50 ? "este usuario no tiene permiso"
            : e?.message || "respuesta de error del servidor";
    return { etiqueta, url, ok: false, error, ms };
  } catch {
    return { etiqueta, url, ok: false, error: "la dirección responde, pero no parece un servidor Subsonic", ms };
  }
}

function pedir(url: URL, timeoutMs: number, certPropio: boolean): Promise<{ status: number; body: string }> {
  return new Promise((resolve, reject) => {
    const mod = url.protocol === "https:" ? https : http;
    const req = mod.request(url, {
      method: "GET", timeout: timeoutMs, headers: { Accept: "application/json" },
      ...(url.protocol === "https:" ? { rejectUnauthorized: !certPropio } : {}),
    }, (res) => {
      const chunks: Buffer[] = [];
      let total = 0;
      res.on("data", (c: Buffer) => { total += c.length; if (total > 1_000_000) req.destroy(new Error("Respuesta demasiado grande")); else chunks.push(c); });
      res.on("end", () => resolve({ status: res.statusCode ?? 0, body: Buffer.concat(chunks).toString("utf8") }));
    });
    req.on("timeout", () => req.destroy(Object.assign(new Error("no responde a tiempo"), { code: "ETIMEDOUT" })));
    req.on("error", reject);
    req.end();
  });
}

export async function ping(etiqueta: string, base: string, cfg: MusicaConfig, password: string): Promise<ResultadoPing> {
  const url = urlLlamada(base, "ping", cfg.usuario, password);
  if (!url) return { etiqueta, url: base, ok: false, error: "la dirección no es válida", ms: 0 };
  const t0 = Date.now();
  try {
    const r = await pedir(url, cfg.timeoutSeg * 1000, cfg.certPropio);
    const ms = Date.now() - t0;
    if (r.status < 200 || r.status >= 300) return { etiqueta, url: base, ok: false, error: `el servidor contestó HTTP ${r.status}`, ms };
    return leerPing(etiqueta, base, r.body, ms);
  } catch (e) {
    const c = (e as NodeJS.ErrnoException).code ?? "";
    const error =
      c === "ENOTFOUND" || c === "EAI_AGAIN" ? "no se encuentra el servidor"
        : c === "ECONNREFUSED" ? "no se puede conectar"
          : c === "ETIMEDOUT" ? "no responde a tiempo"
            : /CERT|SELF_SIGNED|certificate/i.test(c + (e as Error).message) ? "el certificado no es de confianza (activa «Certificado propio» si es el tuyo)"
              : (e as Error).message || "error de red";
    return { etiqueta, url: base, ok: false, error, ms: Date.now() - t0 };
  }
}

export async function probar(cfg: MusicaConfig, password: string): Promise<ResultadoPing[]> {
  const tareas: Promise<ResultadoPing>[] = [];
  if (cfg.urlLocal.trim()) tareas.push(ping("En casa", cfg.urlLocal, cfg, password));
  if (cfg.urlExterna.trim()) tareas.push(ping("Fuera de casa", cfg.urlExterna, cfg, password));
  return Promise.all(tareas);
}

export function parametrosCalidad(cfg: MusicaConfig, wifi: boolean): Record<string, string> {
  const f = wifi ? cfg.formatoWifi : cfg.formatoDatos;
  const k = wifi ? cfg.kbpsWifi : cfg.kbpsDatos;
  return { ...(f !== "original" ? { format: f } : {}), ...(k > 0 ? { maxBitRate: String(k) } : {}) };
}

// ---------- Configuración guardada ----------
const num = (v: unknown, valores: number[], def: number) => (typeof v === "number" && valores.includes(v) ? v : def);
const fmt = (v: unknown, def: Formato): Formato => ((FORMATOS as readonly string[]).includes(v as string) ? (v as Formato) : def);
const txt = (v: unknown, max = 300) => (typeof v === "string" ? v.trim().slice(0, max) : "");

/** Valida lo que llega del navegador y deja la configuración limpia. */
export function limpiar(raw: Partial<Record<keyof MusicaConfig, unknown>>): MusicaConfig {
  const dir = (v: unknown) => { const t = txt(v, 500); return t ? normalizar(t) ?? t : ""; };
  return {
    urlLocal: dir(raw.urlLocal), urlExterna: dir(raw.urlExterna), usuario: txt(raw.usuario, 200),
    certPropio: raw.certPropio === true, scrobble: raw.scrobble !== false,
    timeoutSeg: num(raw.timeoutSeg, TIEMPOS, CONFIG_INICIAL.timeoutSeg),
    formatoWifi: fmt(raw.formatoWifi, CONFIG_INICIAL.formatoWifi), kbpsWifi: num(raw.kbpsWifi, KBPS, CONFIG_INICIAL.kbpsWifi),
    formatoDatos: fmt(raw.formatoDatos, CONFIG_INICIAL.formatoDatos), kbpsDatos: num(raw.kbpsDatos, KBPS, CONFIG_INICIAL.kbpsDatos),
  };
}

function clave(): Buffer {
  const f = join(DATA_DIR, "secreto.key");
  if (existsSync(f)) return Buffer.from(readFileSync(f, "utf8").trim(), "hex");
  const k = randomBytes(32);
  writeFileSync(f, k.toString("hex"), { mode: 0o600 });
  return k;
}

export function cifrar(texto: string, k = clave()): string {
  const iv = randomBytes(12);
  const c = createCipheriv("aes-256-gcm", k, iv);
  const ct = Buffer.concat([c.update(texto, "utf8"), c.final()]);
  return Buffer.concat([iv, c.getAuthTag(), ct]).toString("base64");
}

export function descifrar(b64: string, k = clave()): string | null {
  try {
    const todo = Buffer.from(b64, "base64");
    const d = createDecipheriv("aes-256-gcm", k, todo.subarray(0, 12));
    d.setAuthTag(todo.subarray(12, 28));
    return Buffer.concat([d.update(todo.subarray(28)), d.final()]).toString("utf8");
  } catch {
    return null;
  }
}

const leer = (k: string) => (db.prepare("SELECT value FROM settings WHERE key = ?").get(k) as { value: string } | undefined)?.value;
const escribir = (k: string, v: string) => db.prepare("INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value").run(k, v);

export function config(): MusicaConfig {
  try { return limpiar(JSON.parse(leer("musica") ?? "{}")); } catch { return { ...CONFIG_INICIAL }; }
}
export const password = (): string => { const p = leer("musica_password"); return p ? descifrar(p) ?? "" : ""; };
export const tienePassword = () => password() !== "";

/** Guarda la configuración. `pass`: undefined = no tocar; "" = borrar; otra cosa = la nueva. */
export function guardar(cfg: MusicaConfig, pass?: string) {
  escribir("musica", JSON.stringify(cfg));
  if (pass !== undefined) {
    if (pass === "") db.prepare("DELETE FROM settings WHERE key = 'musica_password'").run();
    else escribir("musica_password", cifrar(pass));
  }
}

// ---------- Biblioteca: el navegador pide a Mementos y Mementos pide al servidor de música ----------
// Así la web no conoce ni la dirección ni la contraseña, y no hay problemas de CORS ni de certificado propio.
export const METODOS_BIBLIOTECA = new Set([
  "getAlbumList2", "getArtists", "getArtist", "getAlbum", "getPlaylists", "getPlaylist", "getSong", "search3", "getCoverArt", "stream",
  // Edición de playlists y aviso de lo escuchado (scrobble)
  "createPlaylist", "updatePlaylist", "deletePlaylist", "scrobble", "setRating",
]);
const PARAMS_PERMITIDOS = [
  "id", "size", "type", "offset", "fromYear", "toYear", "query", "artistCount", "albumCount", "songCount", "songOffset",
  "playlistId", "name", "songId", "songIdToAdd", "songIndexToRemove", "submission", "time", "rating",
];

export interface RespuestaMusica { status: number; headers: Record<string, string>; stream: http.IncomingMessage }

/** Una llamada de biblioteca al servidor de música: prueba primero la dirección de casa y, si no responde, la de fuera. */
export async function biblioteca(metodo: string, query: Record<string, unknown>, range?: string, interno = false): Promise<RespuestaMusica> {
  if (!interno && !METODOS_BIBLIOTECA.has(metodo)) throw new Error("Método no permitido");
  const cfg = config();
  const pass = password();
  const bases = [cfg.urlLocal, cfg.urlExterna].filter((b) => b.trim());
  if (!cfg.usuario || bases.length === 0) throw new Error("Falta configurar el servidor de música");
  let ultimo: unknown = null;
  for (const base of bases) {
    const url = urlLlamada(base, metodo, cfg.usuario, pass);
    if (!url) continue;
    for (const k of PARAMS_PERMITIDOS) {
      const v = query[k];
      // Los parámetros repetidos (varias canciones) llegan como lista
      for (const x of Array.isArray(v) ? v.slice(0, 2000) : [v]) if (typeof x === "string" && x.length < 200) url.searchParams.append(k, x);
    }
    if (metodo === "scrobble" && cfg.scrobble === false) throw new Error("El scrobble está desactivado en Ajustes → Música");
    if (metodo === "stream") for (const [k, v] of Object.entries(parametrosCalidad(cfg, true))) url.searchParams.set(k, v);
    try {
      return await new Promise<RespuestaMusica>((resolve, reject) => {
        const mod = url.protocol === "https:" ? https : http;
        const req = mod.request(url, {
          method: "GET", timeout: (bases.length > 1 ? Math.min(cfg.timeoutSeg, 8) : cfg.timeoutSeg) * 1000,
          headers: { ...(range ? { Range: range } : {}) },
          ...(url.protocol === "https:" ? { rejectUnauthorized: !cfg.certPropio } : {}),
        }, (res) => {
          const h: Record<string, string> = {};
          for (const k of ["content-type", "content-length", "content-range", "accept-ranges"]) { const v = res.headers[k]; if (typeof v === "string") h[k] = v; }
          resolve({ status: res.statusCode ?? 502, headers: h, stream: res });
        });
        req.on("timeout", () => req.destroy(new Error("no responde a tiempo")));
        req.on("error", reject);
        req.end();
      });
    } catch (e) { ultimo = e; }
  }
  throw new Error((ultimo as Error | null)?.message || "No se pudo conectar con el servidor de música");
}

/** Llamada interna al servidor de música (sin lista blanca) que devuelve el `subsonic-response` ya leído. */
export async function subsonicJson(metodo: string, query: Record<string, unknown> = {}): Promise<Record<string, any>> {
  const r = await biblioteca(metodo, query, undefined, true);
  const trozos: Buffer[] = [];
  for await (const t of r.stream) trozos.push(t as Buffer);
  const j = JSON.parse(Buffer.concat(trozos).toString("utf8"))["subsonic-response"];
  if (!j || j.status !== "ok") throw new Error(j?.error?.message ?? "El servidor de música no contestó bien");
  return j;
}

// ---------- Estadísticas de música de la web ----------
export interface EstadisticaCancion { song_id: string; title: string; artist: string; album: string; plays: number; last_played: number; listened_ms: number }

/** Apunta lo escuchado de una canción: `ms` de tiempo y, si `reproduccion`, una reproducción más (cuenta al pasar de 30 s o la mitad). */
export function apuntarEscucha(c: { id: string; title: string; artist?: string; album?: string; ms: number; reproduccion: boolean }) {
  if (!c.id || c.id.length > 200) throw new Error("Falta la canción");
  const ms = Math.max(0, Math.min(Math.round(c.ms), 3_600_000));
  db.prepare(`INSERT INTO music_stats (song_id, title, artist, album, plays, last_played, listened_ms) VALUES (?, ?, ?, ?, ?, ?, ?)
    ON CONFLICT(song_id) DO UPDATE SET title = excluded.title, artist = excluded.artist, album = excluded.album,
      plays = plays + excluded.plays, last_played = CASE WHEN excluded.plays > 0 THEN excluded.last_played ELSE last_played END,
      listened_ms = listened_ms + excluded.listened_ms`)
    .run(c.id, c.title.slice(0, 300), (c.artist ?? "").slice(0, 300), (c.album ?? "").slice(0, 300), c.reproduccion ? 1 : 0, c.reproduccion ? Date.now() : 0, ms);
  // 0.19: cada reproducción con su fecha (calendario y «Tu año»)
  if (c.reproduccion) db.prepare("INSERT INTO music_listens (song_id, title, artist, album, at) VALUES (?, ?, ?, ?, ?)")
    .run(c.id, c.title.slice(0, 300), (c.artist ?? "").slice(0, 300), (c.album ?? "").slice(0, 300), Date.now());
}
export const estadisticaCancion = (id: string) => db.prepare("SELECT * FROM music_stats WHERE song_id = ?").get(id) as EstadisticaCancion | undefined;
export function estadisticasMusica() {
  const t = db.prepare("SELECT COALESCE(SUM(plays),0) AS reproducciones, COALESCE(SUM(listened_ms),0) AS tiempo_ms, COUNT(*) AS canciones FROM music_stats").get() as Record<string, number>;
  const top = db.prepare("SELECT * FROM music_stats WHERE plays > 0 ORDER BY plays DESC, last_played DESC LIMIT 10").all() as unknown as EstadisticaCancion[];
  return { ...t, top };
}

// ---------- Carátula propia de una playlist (API propia de Navidrome ≥ 0.61; experimental) ----------
interface Respuesta { status: number; texto: string }

function peticion(url: URL, opts: { method: string; headers: Record<string, string | number>; body?: Buffer; certPropio: boolean; timeoutMs: number; entero?: boolean }): Promise<Respuesta> {
  return new Promise((resolve, reject) => {
    const mod = url.protocol === "https:" ? https : http;
    const req = mod.request(url, {
      method: opts.method, headers: opts.headers, timeout: opts.timeoutMs,
      ...(url.protocol === "https:" ? { rejectUnauthorized: !opts.certPropio } : {}),
    }, (res) => {
      const trozos: Buffer[] = [];
      res.on("data", (t: Buffer) => trozos.push(t));
      res.on("end", () => resolve({ status: res.statusCode ?? 0, texto: opts.entero ? Buffer.concat(trozos).toString("utf8") : Buffer.concat(trozos).toString("utf8").slice(0, 400) }));
      res.on("error", reject);
    });
    req.on("timeout", () => req.destroy(new Error("no responde a tiempo")));
    req.on("error", reject);
    if (opts.body) req.write(opts.body);
    req.end();
  });
}

/** Cuerpo multipart/form-data con un único campo de archivo. */
export function multipartImagen(campo: string, nombre: string, png: Buffer, limite = `----mementos${randomBytes(8).toString("hex")}`) {
  const cab = Buffer.from(`--${limite}\r\nContent-Disposition: form-data; name="${campo}"; filename="${nombre}"\r\nContent-Type: image/png\r\n\r\n`);
  const pie = Buffer.from(`\r\n--${limite}--\r\n`);
  return { limite, cuerpo: Buffer.concat([cab, png, pie]) };
}

/** Sube `png` como carátula de la playlist. Devuelve lo que contestó Navidrome («HTTP 200: …» si salió bien). */
export async function subirCaratulaLista(id: string, png: Buffer): Promise<{ ok: boolean; texto: string }> {
  if (!/^[\w-]{1,100}$/.test(id)) throw new Error("Playlist no válida");
  if (png.length < 8 || png.length > 2_000_000 || png.readUInt32BE(0) !== 0x89504e47) throw new Error("La imagen debe ser un PNG de menos de 2 MB");
  const cfg = config();
  const bases = [cfg.urlLocal, cfg.urlExterna].map((b) => normalizar(b)).filter((b): b is string => !!b);
  if (!cfg.usuario || bases.length === 0) throw new Error("Falta configurar el servidor de música");
  let ultimo = "";
  for (const base of bases) {
    try {
      const ms = (bases.length > 1 ? Math.min(cfg.timeoutSeg, 8) : cfg.timeoutSeg) * 1000;
      const login = await peticion(new URL(`${base}/auth/login`), {
        method: "POST", certPropio: cfg.certPropio, timeoutMs: ms,
        headers: { "content-type": "application/json" }, body: Buffer.from(JSON.stringify({ username: cfg.usuario, password: password() })),
      });
      if (login.status < 200 || login.status >= 300) return { ok: false, texto: `No se pudo entrar en la API de Navidrome (HTTP ${login.status})` };
      let tk = "";
      try { tk = String(JSON.parse(login.texto).token ?? ""); } catch { /* sin ficha */ }
      if (!tk) return { ok: false, texto: "Navidrome no devolvió ficha de acceso" };
      const { limite, cuerpo } = multipartImagen("image", "portada.png", png);
      const r = await peticion(new URL(`${base}/api/playlist/${id}/image`), {
        method: "POST", certPropio: cfg.certPropio, timeoutMs: ms, body: cuerpo,
        headers: { "x-nd-authorization": `Bearer ${tk}`, "content-type": `multipart/form-data; boundary=${limite}`, "content-length": cuerpo.length },
      });
      return { ok: r.status >= 200 && r.status < 300, texto: `HTTP ${r.status}: ${r.texto}` };
    } catch (e) { ultimo = (e as Error).message; }
  }
  throw new Error(ultimo || "No se pudo conectar con el servidor de música");
}

// ---------- Historial de escuchas (API propia de Navidrome ≥ 0.64) ----------
export interface Scrobble { mediaFileId: string; submissionTime: number }

/** Todas las escuchas que Navidrome tiene apuntadas de este usuario, de la más antigua a la más reciente. */
export async function historialNavidrome(): Promise<Scrobble[]> {
  const cfg = config();
  const bases = [cfg.urlLocal, cfg.urlExterna].map((b) => normalizar(b)).filter((b): b is string => !!b);
  if (!cfg.usuario || bases.length === 0) throw new Error("Falta configurar el servidor de música");
  let ultimo = "";
  for (const base of bases) {
    const ms = (bases.length > 1 ? Math.min(cfg.timeoutSeg, 8) : cfg.timeoutSeg) * 1000;
    let login: Respuesta;
    try {
      login = await peticion(new URL(`${base}/auth/login`), {
        method: "POST", certPropio: cfg.certPropio, timeoutMs: ms, entero: true,
        headers: { "content-type": "application/json" }, body: Buffer.from(JSON.stringify({ username: cfg.usuario, password: password() })),
      });
    } catch (e) { ultimo = (e as Error).message; continue; } // no se llega: probar la otra dirección
    if (login.status < 200 || login.status >= 300) throw new Error(`No se pudo entrar en la API de Navidrome (HTTP ${login.status})`);
    const tk = String((JSON.parse(login.texto) as { token?: string }).token ?? "");
    if (!tk) throw new Error("Navidrome no devolvió ficha de acceso");
    const todas: Scrobble[] = [];
    for (let i = 0; i < 1_000_000; i += 500) {
      const r = await peticion(new URL(`${base}/api/scrobble?_start=${i}&_end=${i + 500}&_sort=submission_time&_order=ASC`), {
        method: "GET", certPropio: cfg.certPropio, timeoutMs: Math.max(ms, 30_000), entero: true, headers: { "x-nd-authorization": `Bearer ${tk}` },
      });
      if (r.status === 404) throw new Error("Tu Navidrome no ofrece el historial: hace falta la versión 0.64 o posterior");
      if (r.status !== 200) throw new Error(`Navidrome respondió HTTP ${r.status}`);
      const pagina = JSON.parse(r.texto) as Scrobble[];
      todas.push(...pagina);
      if (pagina.length < 500) break;
    }
    return todas;
  }
  throw new Error(ultimo || "No se pudo conectar con el servidor de música");
}

// ---------- Valoración de canciones (1–10 en Mementos; a Navidrome va de 1 a 5) ----------
export interface NotaCancion { song_id: string; rating: number; title: string; artist: string; album: string; album_id: string | null; cover: string | null; seconds: number }

/** De mi escala de 10 a la de 5 estrellas de Subsonic: 10→5, 8→4, 1→1 (nunca 0 si hay nota; 0 quita la nota). */
export const notaANavidrome = (n: number) => (n <= 0 ? 0 : Math.max(1, Math.min(5, Math.round(n / 2 + 1e-9))));

export function guardarNota(c: { id: string; nota: number; titulo?: string; artista?: string; album?: string; albumId?: string | null; caratula?: string | null; segundos?: number }) {
  if (!c.id || c.id.length > 200) throw new Error("Falta la canción");
  if (!Number.isInteger(c.nota) || c.nota < 0 || c.nota > 10) throw new Error("La nota va de 1 a 10 estrellas, sin medias");
  if (c.nota === 0) { db.prepare("DELETE FROM music_ratings WHERE song_id = ?").run(c.id); return; }
  db.prepare(`INSERT INTO music_ratings (song_id, rating, title, artist, album, album_id, cover, seconds, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
    ON CONFLICT(song_id) DO UPDATE SET rating = excluded.rating, title = excluded.title, artist = excluded.artist, album = excluded.album,
      album_id = excluded.album_id, cover = excluded.cover, seconds = excluded.seconds, updated_at = excluded.updated_at`)
    .run(c.id, c.nota, (c.titulo ?? "").slice(0, 300), (c.artista ?? "").slice(0, 300), (c.album ?? "").slice(0, 300),
      c.albumId ? String(c.albumId).slice(0, 200) : null, c.caratula ? String(c.caratula).slice(0, 200) : null, Math.max(0, Math.round(c.segundos ?? 0)), Date.now());
}
export const notasCanciones = (min = 1) => db.prepare("SELECT * FROM music_ratings WHERE rating >= ? ORDER BY rating DESC, updated_at DESC LIMIT 2000").all(min) as unknown as NotaCancion[];
/** Avisa a Navidrome (best-effort: si falla, la nota queda guardada en Mementos). */
export async function notaANavidromeEnviar(id: string, nota: number): Promise<boolean> {
  try { await subsonicJson("setRating", { id, rating: String(notaANavidrome(nota)) }); return true; } catch { return false; }
}
