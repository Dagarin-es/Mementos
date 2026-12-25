// Trakt: conexión por código de dispositivo, traer lo ya visto/puntuado y enviar lo nuevo.
// Las apps nuevas de Trakt no tienen «Client Secret» (usan PKCE): basta el Client ID. Si la app tiene secreto (antigua), se manda; si no, el código lleva PKCE.
// El Client ID, el secreto (si hay) y el token se guardan cifrados (como la clave de TMDB).
import { createHash, randomBytes } from "node:crypto";
import { db } from "./db.js";
import { cifrar, descifrar } from "./musica.js";
import * as diario from "./diario.js";

const API = "https://api.trakt.tv";
const leer = (k: string) => (db.prepare("SELECT value FROM settings WHERE key = ?").get(k) as { value: string } | undefined)?.value;
const escribir = (k: string, v: string) => db.prepare("INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value").run(k, v);
const quitar = (k: string) => db.prepare("DELETE FROM settings WHERE key = ?").run(k);

interface Token { access_token: string; refresh_token: string; expires_at: number; usuario: string }

const clientId = () => leer("trakt_id") ?? "";
const secreto = () => { const c = leer("trakt_secret"); return c ? descifrar(c) ?? "" : ""; };
const leerToken = (): Token | null => { const c = leer("trakt_token"); if (!c) return null; try { return JSON.parse(descifrar(c) ?? "null"); } catch { return null; } };
const guardarToken = (t: Token | null) => (t ? escribir("trakt_token", cifrar(JSON.stringify(t))) : quitar("trakt_token"));

export const estado = () => ({ tieneApp: clientId() !== "", conectado: leerToken() !== null, usuario: leerToken()?.usuario ?? "", ultima: Number(leer("trakt_ultima") ?? 0), envio: (leer("trakt_envio") ?? "").split("|").slice(1).join("|") });

export function guardarApp(id: string, secret: string) {
  const a = id.trim(), b = secret.trim();
  if (!a) { quitar("trakt_id"); quitar("trakt_secret"); guardarToken(null); return; }
  escribir("trakt_id", a); if (b) escribir("trakt_secret", cifrar(b)); else quitar("trakt_secret");
}

export const cabeceras = (id: string, token?: string): Record<string, string> => ({
  "Content-Type": "application/json", "trakt-api-version": "2", "trakt-api-key": id, ...(token ? { Authorization: `Bearer ${token}` } : {}),
});

async function post(ruta: string, cuerpo: unknown, token?: string) {
  return fetch(API + ruta, { method: "POST", headers: cabeceras(clientId(), token), body: JSON.stringify(cuerpo), signal: AbortSignal.timeout(20_000) });
}

// ---------- Conexión por código ----------
/** Verificadores PKCE de los códigos pedidos (device_code → verifier); solo en memoria. */
const verificadores = new Map<string, string>();
const base64url = (b: Buffer) => b.toString("base64url");
/** Cuerpo extra de las peticiones OAuth: el secreto solo si la app lo tiene. */
const conSecreto = (o: Record<string, unknown>) => (secreto() ? { ...o, client_secret: secreto() } : o);

export async function pedirCodigo() {
  if (!clientId()) throw new Error("Falta el Client ID de Trakt (Ajustes → General)");
  const verificador = base64url(randomBytes(48));
  const cuerpo: Record<string, unknown> = { client_id: clientId() };
  if (!secreto()) { cuerpo.code_challenge = base64url(createHash("sha256").update(verificador).digest()); cuerpo.code_challenge_method = "S256"; }
  const r = await post("/oauth/device/code", cuerpo);
  if (!r.ok) throw new Error(`Trakt respondió ${r.status} al pedir el código. Revisa el Client ID`);
  const j = (await r.json()) as any;
  verificadores.set(String(j.device_code), verificador);
  return { device_code: String(j.device_code), user_code: String(j.user_code), verification_url: String(j.verification_url), interval: Number(j.interval ?? 5), expires_in: Number(j.expires_in ?? 600) };
}

export async function sondear(device_code: string): Promise<{ estado: "pendiente" | "ok" | "caducado" | "denegado"; usuario?: string }> {
  const v = verificadores.get(device_code);
  const r = await post("/oauth/device/token", secreto() ? conSecreto({ code: device_code, client_id: clientId() }) : { code: device_code, client_id: clientId(), ...(v ? { code_verifier: v } : {}) });
  if (r.status === 200) {
    verificadores.delete(device_code);
    const j = (await r.json()) as any;
    const t: Token = { access_token: j.access_token, refresh_token: j.refresh_token, expires_at: Number(j.created_at ?? Date.now() / 1000) + Number(j.expires_in ?? 7_776_000), usuario: "" };
    try {
      const u = await fetch(API + "/users/settings", { headers: cabeceras(clientId(), t.access_token), signal: AbortSignal.timeout(15_000) });
      if (u.ok) t.usuario = String(((await u.json()) as any)?.user?.username ?? "");
    } catch { /* el nombre es solo informativo */ }
    guardarToken(t);
    return { estado: "ok", usuario: t.usuario };
  }
  if (r.status === 400 || r.status === 429) return { estado: "pendiente" };
  if (r.status === 418) return { estado: "denegado" };
  if (r.status === 404 || r.status === 409 || r.status === 410) { verificadores.delete(device_code); return { estado: "caducado" }; }
  throw new Error(`Trakt respondió ${r.status}`);
}

export async function desconectar() {
  const t = leerToken();
  if (t) { try { await post("/oauth/revoke", conSecreto({ token: t.access_token, client_id: clientId() })); } catch { /* da igual */ } }
  guardarToken(null);
}

async function tokenValido(): Promise<string> {
  const t = leerToken();
  if (!t) throw new Error("Trakt no está conectado");
  if (t.expires_at - Date.now() / 1000 > 86_400) return t.access_token;
  const r = await post("/oauth/token", conSecreto({ refresh_token: t.refresh_token, client_id: clientId(), redirect_uri: "urn:ietf:wg:oauth:2.0:oob", grant_type: "refresh_token" }));
  if (!r.ok) { guardarToken(null); throw new Error("La sesión de Trakt ha caducado: vuelve a conectar"); }
  const j = (await r.json()) as any;
  const n: Token = { ...t, access_token: j.access_token, refresh_token: j.refresh_token, expires_at: Number(j.created_at ?? Date.now() / 1000) + Number(j.expires_in ?? 7_776_000) };
  guardarToken(n);
  return n.access_token;
}

async function pedir(ruta: string): Promise<Response> {
  const tk = await tokenValido();
  for (let intento = 0; ; intento++) {
    const r = await fetch(API + ruta, { headers: cabeceras(clientId(), tk), signal: AbortSignal.timeout(60_000) });
    if (r.status === 429 && intento < 3) { await new Promise((ok) => setTimeout(ok, Math.min(30, Number(r.headers.get("retry-after") ?? 5)) * 1000)); continue; }
    if (!r.ok) throw new Error(`Trakt respondió ${r.status} en ${ruta}`);
    return r;
  }
}

async function get(ruta: string): Promise<any> {
  return (await pedir(ruta)).json();
}

/** Desde julio de 2026 Trakt pagina las listas (sin `page` solo da la primera, 100 elementos): se piden todas las páginas. */
async function getTodo(ruta: string): Promise<any[]> {
  const todo: any[] = [];
  let antes = "";
  for (let pagina = 1; pagina <= 200; pagina++) {
    const r = await pedir(`${ruta}${ruta.includes("?") ? "&" : "?"}page=${pagina}&limit=100`);
    const j = (await r.json()) as any;
    if (!Array.isArray(j) || j.length === 0) break;
    const huella = JSON.stringify(j[0]);
    if (huella === antes) break; // el servidor no pagina: devolvió lo mismo
    antes = huella;
    todo.push(...j);
    const paginas = Number(r.headers.get("x-pagination-page-count") ?? 0);
    if (paginas > 0 && pagina >= paginas) break;
    if (paginas === 0 && j.length < 100) break;
  }
  return todo;
}

// ---------- Traer ----------
export interface Plan {
  tipo: "tv" | "movie"; tmdbId: number; titulo: string; anio: number; estado: diario.Estado; nota: number; visto_en: number;
  eps: string[]; eps_fechas: Record<string, number>; dejada?: boolean;
  /** Trakt dice que has visto todos los capítulos ya emitidos (aired_episodes de Trakt, sin especiales). */
  completa: boolean;
}

const ms = (s?: string) => { const t = s ? Date.parse(s) : NaN; return Number.isFinite(t) ? t : 0; };

/** Junta lo que dice Trakt (visto, notas, pendientes) en una entrada por título, con su id de TMDB. Los títulos sin id de TMDB se cuentan aparte. */
export function planDe(d: { vistasPelis: any[]; vistasSeries: any[]; notasPelis: any[]; notasSeries: any[]; pendPelis: any[]; pendSeries: any[]; dejadas?: any[] }): { plan: Plan[]; sinId: number } {
  const mapa = new Map<string, Plan>();
  let sinId = 0;
  const entrada = (tipo: "tv" | "movie", x: any): Plan | null => {
    const tmdbId = Number(x?.ids?.tmdb ?? 0);
    if (!tmdbId) { sinId++; return null; }
    const k = `${tipo}:${tmdbId}`;
    let p = mapa.get(k);
    if (!p) { p = { tipo, tmdbId, titulo: String(x.title ?? ""), anio: Number(x.year ?? 0), estado: "pendiente", nota: 0, visto_en: 0, eps: [], eps_fechas: {}, completa: false }; mapa.set(k, p); }
    return p;
  };
  for (const e of d.pendPelis) entrada("movie", e.movie);
  for (const e of d.pendSeries) entrada("tv", e.show);
  for (const e of d.vistasPelis) { const p = entrada("movie", e.movie); if (p) { p.estado = "visto"; p.visto_en = ms(e.last_watched_at) || ms(e.last_updated_at); } }
  for (const e of d.vistasSeries) {
    const p = entrada("tv", e.show); if (!p) continue;
    p.estado = "viendo";
    for (const t of e.seasons ?? []) {
      if (!Number(t.number)) continue; // los especiales (temporada 0) no cuentan
      for (const c of t.episodes ?? []) { const k = `${t.number}x${c.number}`; p.eps.push(k); const f = ms(c.last_watched_at); if (f) p.eps_fechas[k] = f; }
    }
    p.visto_en = ms(e.last_watched_at);
    const emitidos = Number(e.show?.aired_episodes ?? 0);
    if (emitidos > 0 && p.eps.length >= emitidos) { p.completa = true; p.estado = "visto"; p.visto_en = Math.max(0, ...Object.values(p.eps_fechas)) || p.visto_en; }
  }
  for (const e of d.dejadas ?? []) { const x = e?.show ?? e; const p = x?.ids?.tmdb ? entrada("tv", x) : null; if (p) p.dejada = true; }
  for (const e of d.notasPelis) { const p = entrada("movie", e.movie); if (p) { p.nota = Number(e.rating) || 0; if (p.estado === "pendiente") { p.estado = "visto"; p.visto_en = ms(e.rated_at); } } }
  for (const e of d.notasSeries) { const p = entrada("tv", e.show); if (p) { p.nota = Number(e.rating) || 0; if (p.estado === "pendiente") { p.estado = "visto"; p.visto_en = ms(e.rated_at); } } }
  return { plan: [...mapa.values()], sinId };
}

/** Mete una entrada de Trakt en el diario: si ya existe solo rellena lo que falta (lo tuyo manda); si no, la crea con título y carátula de TMDB. */
export async function aplicar(p: Plan): Promise<"nuevo" | "actualizado" | "igual"> {
  const ya = db.prepare("SELECT id FROM media_items WHERE tipo = ? AND tmdb_id = ?").get(p.tipo, p.tmdbId) as { id: number } | undefined;
  if (!ya) {
    let meta: Partial<diario.Resultado> & { totalEps?: number } = { titulo: p.titulo, anio: p.anio };
    try { meta = await diario.detalle(p.tipo, p.tmdbId); } catch { /* sin clave de TMDB o fallo: se queda el título de Trakt */ }
    const total = (meta as any).totalEps ?? 0;
    let estado = p.estado, visto = p.visto_en;
    if (p.tipo === "tv" && p.eps.length > 0) {
      if (p.completa) { estado = "visto"; visto = p.visto_en; }
      else if (total > 0 && p.eps.length >= total) { estado = "visto"; visto = Math.max(0, ...Object.values(p.eps_fechas)) || visto; } else { estado = p.estado === "visto" && total === 0 ? "visto" : "viendo"; visto = estado === "visto" ? visto : 0; }
    }
    if (p.tipo === "tv" && p.dejada && estado !== "visto") { estado = "dejada"; visto = Math.max(0, ...Object.values(p.eps_fechas)); }
    diario.crear({ tipo: p.tipo, tmdb_id: p.tmdbId, titulo: meta.titulo || p.titulo, anio: meta.anio || p.anio, poster: meta.poster ?? null, sinopsis: meta.sinopsis ?? "", estreno: meta.estreno ?? "",
      estado, nota: p.nota, visto_en: estado === "visto" ? visto || Date.now() : estado === "dejada" ? visto : 0, eps: p.eps, eps_fechas: p.eps_fechas, total_eps: total });
    return "nuevo";
  }
  const it = diario.uno(ya.id)!;
  const cambios: Record<string, unknown> = {};
  if (it.nota === 0 && p.nota > 0) cambios.nota = p.nota;
  if (p.tipo === "movie") {
    if (it.estado === "pendiente" && p.estado === "visto") { cambios.estado = "visto"; cambios.visto_en = p.visto_en || Date.now(); }
  } else if (p.eps.length > 0) {
    const eps = [...new Set([...it.eps, ...p.eps])];
    if (eps.length !== it.eps.length) { cambios.eps = eps; cambios.eps_fechas = { ...p.eps_fechas, ...it.eps_fechas }; }
  } else if (it.estado === "pendiente" && p.estado === "visto") { cambios.estado = "visto"; cambios.visto_en = p.visto_en || Date.now(); }
  // Trakt dice que la serie está completa y aquí sigue en «viendo»: pasa a «vista» con la fecha del último capítulo (una nota o un «visto» tuyo no se toca)
  const pasaAVista = p.tipo === "tv" && p.completa && it.estado !== "visto" && it.estado !== "dejada";
  // Trakt la tiene como «dropped»: aquí pasa a «dejada» (si no estaba ya vista)
  const pasaADejada = p.tipo === "tv" && !!p.dejada && (it.estado === "pendiente" || it.estado === "viendo") && !pasaAVista;
  if (Object.keys(cambios).length === 0 && !pasaAVista && !pasaADejada) return "igual";
  if (Object.keys(cambios).length) diario.cambiar(ya.id, cambios);
  if (pasaAVista) {
    const f = diario.uno(ya.id)!;
    diario.cambiar(ya.id, { estado: "visto", visto_en: Math.max(0, ...Object.values(f.eps_fechas)) || p.visto_en || Date.now() });
  }
  if (pasaADejada) diario.cambiar(ya.id, { estado: "dejada" });
  return "actualizado";
}

const ULTIMA = "trakt_ultima";
export const ultimaSincronizacion = () => Number(leer(ULTIMA) ?? 0);

/** Sincronización automática: cada 6 horas, si Trakt está conectado. */
export const SEIS_HORAS = 6 * 3600 * 1000;
export function iniciarAuto() {
  const vuelta = () => { if (leerToken() && Date.now() - ultimaSincronizacion() > SEIS_HORAS - 60_000) traer(); };
  setTimeout(vuelta, 30_000).unref?.();
  setInterval(vuelta, 30 * 60 * 1000).unref?.();
}

/** Diagnóstico de un título: qué dice Trakt (id de TMDB, capítulos emitidos y vistos, nota) y qué hay en el diario. */
export async function comprobarTitulo(q: string): Promise<string[]> {
  const norm = (s: string) => s.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase().trim();
  const n = norm(q); if (!n) return ["Escribe un título."];
  const [vistas, notas, pend] = await Promise.all([getTodo("/sync/watched/shows?extended=full"), getTodo("/sync/ratings/shows"), getTodo("/sync/watchlist/shows")]);
  const out: string[] = [];
  const mias = diario.lista("tv").filter((x) => norm(x.titulo).includes(n));
  const ids = new Set(mias.map((x) => x.tmdb_id).filter((x) => x > 0));
  // Trakt guarda el título original/inglés: se cruza también por el id de TMDB de lo que hay en Mementos
  const coincide = (x: any) => norm(String(x?.show?.title ?? "")).includes(n) || ids.has(Number(x?.show?.ids?.tmdb));
  for (const e of vistas.filter(coincide)) {
    const regulares = (e.seasons ?? []).filter((t: any) => Number(t.number) > 0);
    const vistos = regulares.reduce((a: number, t: any) => a + (t.episodes ?? []).length, 0);
    const nota = notas.find((x: any) => x?.show?.ids?.trakt === e.show?.ids?.trakt)?.rating ?? "sin nota";
    out.push(`Trakt (visto): «${e.show.title}» ${e.show.year ?? ""}, id TMDB ${e.show?.ids?.tmdb ?? "NINGUNO"}, emitidos ${e.show?.aired_episodes ?? "?"}, capítulos vistos ${vistos} (temporadas: ${regulares.map((t: any) => `${t.number}:${(t.episodes ?? []).length}`).join(" ") || "ninguna"}), reproducciones ${e.plays ?? "?"}, nota ${nota}.`);
  }
  for (const e of vistas.filter(coincide)) {
    if (!e.show?.ids?.trakt) continue;
    try {
      const pr = await get(`/shows/${e.show.ids.trakt}/progress/watched?specials=false&hidden=true`);
      out.push(`Trakt (progreso de «${e.show.title}»): emitidos ${pr.aired ?? "?"}, completados ${pr.completed ?? "?"}, último visto ${pr.last_watched_at ?? "nunca"}, temporadas: ${(pr.seasons ?? []).map((t: any) => `${t.number}:${(t.episodes ?? []).filter((c: any) => c.completed).length}/${(t.episodes ?? []).length}`).join(" ") || "ninguna"}. Claves de la entrada de «visto»: ${Object.keys(e).join(", ")}.`);
    } catch (err) { out.push(`Trakt (progreso) falló: ${err instanceof Error ? err.message : String(err)}`); }
  }
  for (const e of notas.filter(coincide)) if (!vistas.some((v: any) => v?.show?.ids?.trakt === e.show?.ids?.trakt)) out.push(`Trakt (solo nota): «${e.show.title}», id TMDB ${e.show?.ids?.tmdb ?? "NINGUNO"}, nota ${e.rating}. No consta con capítulos vistos.`);
  for (const e of pend.filter(coincide)) out.push(`Trakt (pendiente/watchlist): «${e.show.title}», id TMDB ${e.show?.ids?.tmdb ?? "NINGUNO"}.`);
  try {
    const dj = await getTodo("/users/hidden/dropped?type=show");
    const suyas = dj.filter(coincide);
    for (const e of suyas) out.push(`Trakt (dejadas): «${e.show?.title}» está en la lista de dejadas.`);
    if (!suyas.length && (mias.length || out.length)) out.push(`Trakt (dejadas): no está en la lista (${dj.length} series dejadas en Trakt).`);
  } catch (e) { out.push(`Trakt (dejadas) falló: ${e instanceof Error ? e.message : String(e)}`); }
  if (ultimoEnvio()) out.push(`Último envío a Trakt: ${ultimoEnvio().split("|").slice(1).join("|")}`);
  if (!out.length) out.push("Trakt no tiene ninguna serie con ese título ni con el id de TMDB de la de Mementos (ni vista, ni con nota, ni pendiente).");
  for (const it of mias) out.push(`Mementos: «${it.titulo}» id TMDB ${it.tmdb_id}, estado ${it.estado}, capítulos ${it.eps.length}/${it.total_eps}, nota ${it.nota}.`);
  return out;
}

/** Desde 2026 la lista de series vistas ya no trae los capítulos: se piden por el progreso de cada serie (con los emitidos). */
export async function rellenarSinCapitulos(vistasSeries: any[]): Promise<number> {
  const faltan = vistasSeries.filter((e) => !(e.seasons ?? []).some((t: any) => Number(t.number) > 0 && (t.episodes ?? []).length > 0) && e.show?.ids?.trakt);
  let hechas = 0, i = 0;
  const obrero = async () => {
    while (i < faltan.length) {
      const e = faltan[i++];
      try {
        const pr = await get(`/shows/${e.show.ids.trakt}/progress/watched?specials=false&hidden=true`);
        const seasons = (pr.seasons ?? []).map((t: any) => ({ number: t.number, episodes: (t.episodes ?? []).filter((c: any) => c.completed).map((c: any) => ({ number: c.number, last_watched_at: c.last_watched_at })) })).filter((t: any) => t.episodes.length);
        if (Number(pr.aired) > 0) e.show.aired_episodes = Number(pr.aired);
        if (seasons.length) { e.seasons = seasons; hechas++; }
      } catch { /* se queda sin capítulos */ }
    }
  };
  await Promise.all([obrero(), obrero(), obrero(), obrero()]);
  return hechas;
}

export interface Progreso { estado: "libre" | "corriendo" | "listo" | "error"; hechos: number; total: number; nuevos: number; actualizados: number; sinId: number; mensaje: string; detalle: string }
let progreso: Progreso = { estado: "libre", hechos: 0, total: 0, nuevos: 0, actualizados: 0, sinId: 0, mensaje: "", detalle: "" };
export const verProgreso = () => progreso;

/** Trae todo de Trakt en segundo plano; el progreso se consulta con verProgreso(). */
export function traer(): Progreso {
  if (progreso.estado === "corriendo") return progreso;
  progreso = { estado: "corriendo", hechos: 0, total: 0, nuevos: 0, actualizados: 0, sinId: 0, mensaje: "Leyendo Trakt…", detalle: "" };
  (async () => {
    try {
      const [vistasPelis, vistasSeries, notasPelis, notasSeries, pendPelis, pendSeries] = await Promise.all([
        getTodo("/sync/watched/movies"), getTodo("/sync/watched/shows?extended=full"), getTodo("/sync/ratings/movies"), getTodo("/sync/ratings/shows"), getTodo("/sync/watchlist/movies"), getTodo("/sync/watchlist/shows"),
      ]);
      const dejadas = await getTodo("/users/hidden/dropped?type=show").catch(() => [] as any[]);
      const rellenadas = await rellenarSinCapitulos(vistasSeries);
      const { plan, sinId } = planDe({ vistasPelis, vistasSeries, notasPelis, notasSeries, pendPelis, pendSeries, dejadas });
      progreso.total = plan.length; progreso.sinId = sinId; progreso.mensaje = "Añadiendo al diario…";
      const series = plan.filter((p) => p.tipo === "tv"), pelis = plan.filter((p) => p.tipo === "movie");
      progreso.detalle = `Trakt: ${vistasPelis.length} películas vistas, ${vistasSeries.length} series con capítulos vistos (${series.filter((p) => p.completa).length} completas según Trakt), ${notasPelis.length + notasSeries.length} notas, ${pendPelis.length + pendSeries.length} pendientes. En el plan: ${pelis.length} películas y ${series.length} series.${rellenadas ? ` Capítulos pedidos aparte a Trakt para ${rellenadas} series.` : ""}`;
      let errores = 0, primero = "";
      let i = 0;
      const obrero = async () => {
        while (i < plan.length) {
          const p = plan[i++];
          try { const r = await aplicar(p); if (r === "nuevo") progreso.nuevos++; else if (r === "actualizado") progreso.actualizados++; } catch (e) { errores++; if (!primero) primero = `${p.titulo}: ${e instanceof Error ? e.message : String(e)}`; }
          progreso.hechos++;
        }
      };
      await Promise.all([obrero(), obrero(), obrero(), obrero()]);
      if (errores) progreso.detalle += ` Con error: ${errores} (primero: ${primero}).`;
      progreso.estado = "listo"; progreso.mensaje = ""; escribir(ULTIMA, String(Date.now()));
    } catch (e) { progreso.estado = "error"; progreso.mensaje = e instanceof Error ? e.message : String(e); }
  })();
  return progreso;
}

// ---------- Enviar ----------
const iso = (t: number) => new Date(t || Date.now()).toISOString();

/** Lo que hay que mandar a Trakt al cambiar una ficha: película vista, capítulos nuevos y nota. Nunca borra nada de Trakt salvo quitar una nota. */
export function cargas(antes: diario.Item | undefined, d: diario.Item) {
  if (!d.tmdb_id) return [];
  const out: { ruta: string; cuerpo: unknown }[] = [];
  const ids = { tmdb: d.tmdb_id };
  if (d.tipo === "movie" && d.estado === "visto" && antes?.estado !== "visto") out.push({ ruta: "/sync/history", cuerpo: { movies: [{ ids, watched_at: iso(d.visto_en) }] } });
  if (d.tipo === "tv") {
    const nuevos = d.eps.filter((k) => !(antes?.eps ?? []).includes(k));
    if (nuevos.length) {
      const porTemp = new Map<number, { number: number; watched_at: string }[]>();
      for (const k of nuevos) { const [t, e] = k.split("x").map(Number); if (!t || !e) continue; (porTemp.get(t) ?? porTemp.set(t, []).get(t)!).push({ number: e, watched_at: iso(d.eps_fechas[k] ?? 0) }); }
      if (porTemp.size) out.push({ ruta: "/sync/history", cuerpo: { shows: [{ ids, seasons: [...porTemp].map(([number, episodes]) => ({ number, episodes })) }] } });
    }
  }
  // «Dejada»: en Trakt se oculta de «Dropped»/progreso (el historial se conserva); nunca se marca como pendiente. Al volver a verla, se quita de ahí.
  if (d.tipo === "tv" && d.estado === "dejada" && antes?.estado !== "dejada") out.push({ ruta: "/users/hidden/dropped", cuerpo: { shows: [{ ids, hidden_at: iso(0) }] } });
  if (d.tipo === "tv" && d.estado !== "dejada" && antes?.estado === "dejada") out.push({ ruta: "/users/hidden/dropped/remove", cuerpo: { shows: [{ ids }] } });
  const clave = d.tipo === "movie" ? "movies" : "shows";
  if (d.nota !== (antes?.nota ?? 0)) {
    if (d.nota > 0) out.push({ ruta: "/sync/ratings", cuerpo: { [clave]: [{ ids, rating: d.nota, rated_at: iso(0) }] } });
    else out.push({ ruta: "/sync/ratings/remove", cuerpo: { [clave]: [{ ids }] } });
  }
  return out;
}

/** Lo que contesta Trakt, en una línea que se pueda leer en Ajustes. */
export function respuestaTrakt(titulo: string, ruta: string, status: number, j: any): string {
  const contar = (o: any) => Object.values(o ?? {}).reduce((a: number, x: any) => a + (Array.isArray(x) ? x.length : Number(x) || 0), 0) as number;
  const que = ruta === "/users/hidden/dropped" ? "dejada" : ruta === "/users/hidden/dropped/remove" ? "quitar de dejadas" : ruta.includes("ratings") ? "nota" : "visionado";
  if (status < 200 || status >= 300) return `«${titulo}» (${que}): Trakt ha respondido con el error ${status}.`;
  if (contar(j?.not_found) > 0) return `«${titulo}» (${que}): Trakt no reconoce el título.`;
  const n = contar(j?.added) + contar(j?.deleted);
  return `«${titulo}» (${que}): Trakt la ha aceptado (${status}${j?.added || j?.deleted ? `, cambios: ${n}` : ""}).`;
}
export const ultimoEnvio = () => leer("trakt_envio") ?? "";

export async function empujar(antes: diario.Item | undefined, d: diario.Item) {
  if (!leerToken()) return;
  const apuntar = (texto: string) => escribir("trakt_envio", `${new Date().toISOString()}|${texto}`);
  try {
    const tk = await tokenValido();
    for (const c of cargas(antes, d)) {
      const r = await fetch(API + c.ruta, { method: "POST", headers: cabeceras(clientId(), tk), body: JSON.stringify(c.cuerpo), signal: AbortSignal.timeout(20_000) });
      const j = await r.json().catch(() => null);
      // Se apunta lo de las dejadas siempre, y del resto solo lo que falla
      const texto = respuestaTrakt(d.titulo, c.ruta, r.status, j);
      if (c.ruta.startsWith("/users/hidden/dropped") || !r.ok || texto.includes("no reconoce")) apuntar(texto);
    }
  } catch (e) { apuntar(`«${d.titulo}»: no se ha podido enviar a Trakt (${e instanceof Error ? e.message : String(e)}).`); }
}


// ---------- Subir todo (exportar) ----------
export interface YaEnTrakt { pelis: Set<number>; caps: Set<string>; notasPelis: Set<number>; notasSeries: Set<number>; pendPelis: Set<number>; pendSeries: Set<number>; series: Set<number>; dejadas?: Set<number> }
export interface Subida { ruta: string; cuerpo: Record<string, unknown[]>; que: "vistos" | "notas" | "pendientes" | "dejadas"; cuantos: number }

/** Lo que está en Mementos y no en Trakt, en tandas. Las fechas son las tuyas; un capítulo sin fecha va con la de estreno. */
export function porSubir(items: diario.Item[], ya: YaEnTrakt, tanda = 100): Subida[] {
  const hist: { clave: "movies" | "shows"; v: unknown; n: number }[] = [], notas: typeof hist = [], pend: typeof hist = [], dej: typeof hist = [];
  const cuando = (t: number) => (t ? new Date(t).toISOString() : "released");
  for (const d of items) {
    if (!d.tmdb_id || (d.tipo !== "movie" && d.tipo !== "tv")) continue;
    const ids = { tmdb: d.tmdb_id };
    if (d.tipo === "movie") {
      if (d.estado === "visto" && !ya.pelis.has(d.tmdb_id)) for (const t of [d.visto_en, ...d.revistas]) hist.push({ clave: "movies", v: { ids, watched_at: cuando(t) }, n: 1 });
      if (d.nota > 0 && !ya.notasPelis.has(d.tmdb_id)) notas.push({ clave: "movies", v: { ids, rating: d.nota }, n: 1 });
      if (d.estado === "pendiente" && !ya.pendPelis.has(d.tmdb_id) && !ya.pelis.has(d.tmdb_id)) pend.push({ clave: "movies", v: { ids }, n: 1 });
    } else {
      const porTemp = new Map<number, { number: number; watched_at: string }[]>();
      let n = 0;
      for (const k of d.eps) {
        const [t, e] = k.split("x").map(Number);
        if (!t || !e || ya.caps.has(`${d.tmdb_id}:${k}`)) continue;
        (porTemp.get(t) ?? porTemp.set(t, []).get(t)!).push({ number: e, watched_at: cuando(d.eps_fechas[k] ?? 0) }); n++;
      }
      if (n) hist.push({ clave: "shows", v: { ids, seasons: [...porTemp].map(([number, episodes]) => ({ number, episodes })) }, n });
      if (d.estado === "dejada" && !ya.dejadas?.has(d.tmdb_id)) dej.push({ clave: "shows", v: { ids, hidden_at: new Date().toISOString() }, n: 1 });
      if (d.nota > 0 && !ya.notasSeries.has(d.tmdb_id)) notas.push({ clave: "shows", v: { ids, rating: d.nota }, n: 1 });
      if (d.estado === "pendiente" && d.eps.length === 0 && !ya.pendSeries.has(d.tmdb_id) && !ya.series.has(d.tmdb_id)) pend.push({ clave: "shows", v: { ids }, n: 1 });
    }
  }
  const tandas = (ruta: string, que: Subida["que"], l: typeof hist) => {
    const out: Subida[] = [];
    let a: Subida | undefined, n = 0;
    for (const x of l) {
      if (!a || n + x.n > tanda) { a = { ruta, que, cuerpo: {}, cuantos: 0 }; out.push(a); n = 0; }
      (a.cuerpo[x.clave] ??= []).push(x.v); a.cuantos += x.n; n += x.n;
    }
    return out;
  };
  return [...tandas("/sync/history", "vistos", hist), ...tandas("/sync/ratings", "notas", notas), ...tandas("/sync/watchlist", "pendientes", pend), ...tandas("/users/hidden/dropped", "dejadas", dej)];
}

const tmdbDe = (e: any) => Number((e?.movie ?? e?.show)?.ids?.tmdb ?? 0);
export interface Subiendo { estado: "libre" | "corriendo" | "listo" | "error"; hechos: number; total: number; mensaje: string }
let subiendo: Subiendo = { estado: "libre", hechos: 0, total: 0, mensaje: "" };
export const verSubida = () => subiendo;

/** Sube a Trakt lo que falta. Antes lee lo que Trakt ya tiene para no duplicar. Nunca borra. */
export function subirTodo(): Subiendo {
  if (subiendo.estado === "corriendo") return subiendo;
  if (!leerToken()) throw new Error("Trakt no está conectado: se conecta en Ajustes → Series y pelis");
  subiendo = { estado: "corriendo", hechos: 0, total: 0, mensaje: "Leyendo lo que ya tiene Trakt…" };
  (async () => {
    const puestos = { vistos: 0, notas: 0, pendientes: 0, dejadas: 0 };
    const resumen = () => `Subidos: ${puestos.vistos} visionados, ${puestos.notas} notas, ${puestos.pendientes} pendientes y ${puestos.dejadas} dejadas.`;
    try {
      const [vp, vs, np, ns, pp, ps] = await Promise.all([
        getTodo("/sync/watched/movies"), getTodo("/sync/watched/shows?extended=full"), getTodo("/sync/ratings/movies"), getTodo("/sync/ratings/shows"), getTodo("/sync/watchlist/movies"), getTodo("/sync/watchlist/shows"),
      ]);
      await rellenarSinCapitulos(vs);
      const dj = await getTodo("/users/hidden/dropped?type=show").catch(() => [] as any[]); // si no se puede leer, se vuelven a mandar: no duplica
      const caps = new Set<string>();
      for (const e of vs) for (const t of e.seasons ?? []) for (const c of t.episodes ?? []) caps.add(`${tmdbDe(e)}:${t.number}x${c.number}`);
      const ids = (l: any[]) => new Set(l.map(tmdbDe));
      const lista = porSubir([...diario.lista("movie"), ...diario.lista("tv")], { pelis: ids(vp), series: ids(vs), caps, notasPelis: ids(np), notasSeries: ids(ns), pendPelis: ids(pp), pendSeries: ids(ps), dejadas: ids(dj) });
      subiendo = { ...subiendo, total: lista.length, mensaje: "Subiendo…" };
      const limite: string[] = [];
      let noEstan = 0;
      for (const s of lista) {
        if (limite.includes(s.que)) { subiendo.hechos++; continue; }
        for (let intento = 0; ; intento++) {
          const r = await post(s.ruta, s.cuerpo, await tokenValido());
          if (r.status === 429 && intento < 4) { await new Promise((ok) => setTimeout(ok, Math.min(60, Number(r.headers.get("retry-after") ?? 5)) * 1000)); continue; }
          if (r.status === 420) { limite.push(s.que); break; }
          if (!r.ok) throw new Error(`Trakt respondió ${r.status} al subir ${s.que}`);
          const j = (await r.json().catch(() => ({}))) as any;
          const faltan = Object.values(j?.not_found ?? {}).reduce((a: number, x: any) => a + (x?.length ?? 0), 0) as number;
          noEstan += faltan; puestos[s.que] += Math.max(0, s.cuantos - faltan);
          break;
        }
        subiendo.hechos++;
        await new Promise((ok) => setTimeout(ok, 1100)); // Trakt admite un envío por segundo
      }
      subiendo = { ...subiendo, estado: "listo", mensaje: (lista.length ? resumen() : "Trakt ya lo tenía todo.") + (noEstan ? ` Trakt no reconoce ${noEstan}.` : "") + (limite.length ? ` Trakt no admite más ${limite.join(" ni ")} en tu cuenta (límite de las cuentas gratuitas).` : "") };
    } catch (e) { subiendo = { ...subiendo, estado: "error", mensaje: `${e instanceof Error ? e.message : String(e)}. ${resumen()}` }; }
  })();
  return subiendo;
}

// ---------- Fechas de reserva (0.22) ----------
/** Próximo capítulo de una serie según Trakt, para cuando TMDB no tiene día. La hora de Trakt (UTC) se pasa al día de España. */
export function diaEnEspana(iso: string): string {
  const d = new Date(iso); if (Number.isNaN(d.getTime())) return "";
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Europe/Madrid", year: "numeric", month: "2-digit", day: "2-digit" }).format(d);
}
const cacheReserva = new Map<number, { t: number; v: { fecha: string; t: number; e: number } | null }>();
async function proximoEpisodio(tmdbId: number): Promise<{ fecha: string; t: number; e: number } | null> {
  const c = cacheReserva.get(tmdbId); if (c && Date.now() - c.t < 12 * 3600_000) return c.v;
  if (!leerToken() || !clientId()) return null;
  const busca = (await (await pedir(`/search/tmdb/${tmdbId}?type=show`)).json()) as any[];
  const id = busca?.[0]?.show?.ids?.trakt; let v: { fecha: string; t: number; e: number } | null = null;
  if (id) {
    const tk = await tokenValido();
    const r = await fetch(`${API}/shows/${id}/next_episode?extended=full`, { headers: cabeceras(clientId(), tk), signal: AbortSignal.timeout(20_000) });
    if (r.status === 200) { const j = (await r.json()) as any; const f = diaEnEspana(String(j.first_aired ?? "")); if (f) v = { fecha: f, t: Number(j.season ?? 0), e: Number(j.number ?? 0) }; }
  }
  cacheReserva.set(tmdbId, { t: Date.now(), v }); return v;
}
diario.registrarFechaDeReserva(proximoEpisodio);
