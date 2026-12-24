// Jellyfin (0.25): trae lo visto y lo que hay en las bibliotecas elegidas. Solo lee: nunca escribe en Jellyfin.
// Lo visto entra solo si aquí no estaba (no pisa fechas); lo que hay sin ver entra como «pendiente»; si Jellyfin da una fecha de
// visionado más reciente que la de la vez anterior en un título ya visto, se anota «la he vuelto a ver». La clave de API va cifrada.
import { db } from "./db.js";
import { cifrar, descifrar } from "./musica.js";
import * as diario from "./diario.js";

const leer = (k: string) => (db.prepare("SELECT value FROM settings WHERE key = ?").get(k) as { value: string } | undefined)?.value;
const escribir = (k: string, v: string) => db.prepare("INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value").run(k, v);
const quitar = (k: string) => db.prepare("DELETE FROM settings WHERE key = ?").run(k);

const urlCasa = () => leer("jf_url_casa") ?? "";
const urlFuera = () => leer("jf_url_fuera") ?? "";
const clave = () => { const c = leer("jf_clave"); return c ? descifrar(c) ?? "" : ""; };
const bibliotecasElegidas = (): string[] => { try { return JSON.parse(leer("jf_bibliotecas") ?? "[]"); } catch { return []; } };

export interface Biblioteca { id: string; nombre: string; tipo: "movie" | "tv" }
export interface Usuario { id: string; nombre: string }

export const estado = () => ({
  urlCasa: urlCasa(), urlFuera: urlFuera(), tieneClave: clave() !== "", usuarioId: leer("jf_usuario_id") ?? "", usuarioNombre: leer("jf_usuario_nombre") ?? "",
  bibliotecas: bibliotecasElegidas(), auto: (leer("jf_auto") ?? "1") === "1", ultima: Number(leer("jf_ultima") ?? 0),
});

export function guardar(b: { urlCasa?: string; urlFuera?: string; clave?: string; usuarioId?: string; usuarioNombre?: string; bibliotecas?: string[]; auto?: boolean }) {
  const url = (s: string) => s.trim().replace(/\/+$/, "");
  if (typeof b.urlCasa === "string") escribir("jf_url_casa", url(b.urlCasa));
  if (typeof b.urlFuera === "string") escribir("jf_url_fuera", url(b.urlFuera));
  if (typeof b.clave === "string" && b.clave.trim()) escribir("jf_clave", cifrar(b.clave.trim()));
  if (typeof b.usuarioId === "string") { escribir("jf_usuario_id", b.usuarioId); escribir("jf_usuario_nombre", b.usuarioNombre ?? ""); if (b.bibliotecas === undefined) quitar("jf_bibliotecas"); }
  if (Array.isArray(b.bibliotecas)) escribir("jf_bibliotecas", JSON.stringify(b.bibliotecas.map(String)));
  if (typeof b.auto === "boolean") escribir("jf_auto", b.auto ? "1" : "0");
  return estado();
}
export const quitarClave = () => { quitar("jf_clave"); return estado(); };

const listo = () => (urlCasa() || urlFuera()) && clave() !== "" && (leer("jf_usuario_id") ?? "") !== "" && bibliotecasElegidas().length > 0;

/** La dirección que responde: primero la de casa (3 s), después la de fuera. */
async function base(): Promise<string> {
  const c = [urlCasa(), urlFuera()].filter(Boolean);
  for (const [i, b] of c.entries()) {
    try { const r = await fetch(`${b}/System/Info/Public`, { signal: AbortSignal.timeout(i === 0 && c.length > 1 ? 3000 : 10000) }); if (r.ok) return b; } catch { /* siguiente */ }
  }
  throw new Error("No llego a Jellyfin (ni en casa ni fuera). Revisa las direcciones");
}

/** Cabeceras de la clave: la oficial (`Authorization: MediaBrowser`) y la antigua (`X-Emby-Token`), por si el servidor solo entiende una. */
export const cabecerasJf = (k: string): Record<string, string> => ({
  Authorization: `MediaBrowser Client="Mementos", Device="Mementos", DeviceId="mementos", Version="0.25", Token="${k.replace(/"/g, "")}"`,
  "X-Emby-Token": k, Accept: "application/json",
});

async function get(b: string, ruta: string): Promise<any> {
  const pedir = async (url: string, headers: Record<string, string>) => {
    try { return await fetch(url, { headers, signal: AbortSignal.timeout(60_000) }); } catch { throw new Error(`No se pudo conectar con Jellyfin (${new URL(b).host})`); }
  };
  let r = await pedir(b + ruta, cabecerasJf(clave()));
  // Último recurso: la clave como parámetro de la dirección
  if (r.status === 401 || r.status === 403) { const r2 = await pedir(b + ruta + (ruta.includes("?") ? "&" : "?") + "api_key=" + encodeURIComponent(clave()), { Accept: "application/json" }); if (r2.ok) r = r2; }
  if (r.status === 401 || r.status === 403) throw new Error(`${new URL(b).host} respondió ${r.status}: no acepta la clave de API. Si es Jellyfin, revisa que sea una clave de Panel → Claves de API; si hay un proxy con acceso (Authelia…) delante, es él quien la rechaza`);
  if (!r.ok) throw new Error(`Jellyfin respondió ${r.status} en ${ruta.split("?")[0]}`);
  const j = await r.json();
  return Array.isArray(j) ? { Items: j } : j;
}

export async function usuarios(): Promise<Usuario[]> {
  const j = await get(await base(), "/Users");
  return (j.Items as any[]).map((u) => ({ id: u.Id, nombre: u.Name ?? "" }));
}
export async function bibliotecas(): Promise<Biblioteca[]> {
  const uid = leer("jf_usuario_id") ?? ""; if (!uid) throw new Error("Falta elegir el usuario");
  const j = await get(await base(), `/Users/${uid}/Views`);
  return (j.Items as any[]).flatMap((v) => { const t = v.CollectionType === "movies" ? "movie" : v.CollectionType === "tvshows" ? "tv" : null; return t ? [{ id: v.Id, nombre: v.Name ?? "", tipo: t as "movie" | "tv" }] : []; });
}

const ms = (s?: string | null) => { const t = s ? Date.parse(s) : NaN; return Number.isFinite(t) ? t : 0; };
const tmdbDe = (o: any): number => Number(o?.ProviderIds?.Tmdb ?? o?.ProviderIds?.tmdb ?? 0) || 0;

async function todos(b: string, params: string): Promise<any[]> {
  const uid = leer("jf_usuario_id") ?? "";
  const out: any[] = []; let inicio = 0;
  for (;;) {
    const j = await get(b, `/Users/${uid}/Items?${params}&StartIndex=${inicio}&Limit=500`);
    const l = (j.Items ?? []) as any[]; out.push(...l); inicio += l.length;
    if (l.length === 0 || inicio >= (j.TotalRecordCount ?? inicio)) break;
  }
  return out;
}

export interface Plan { tipo: diario.Tipo; tmdbId: number; titulo: string; anio: number; visto: boolean; ultima: number; completa: boolean; eps: string[]; fechas: Record<string, number>; aMedias?: boolean }

/** Por dónde va lo que está a medias: capítulo («2x5», vacío en películas), segundos vistos, duración y cuándo. */
export interface Punto { ep: string; pos: number; dur: number; at: number }
export type Puntos = Record<string, Punto>;
const seg = (ticks: unknown) => Math.round(Number(ticks ?? 0) / 10_000_000);

/** De lo que Jellyfin tiene a medias, un punto por título (el más reciente). `series` traduce el id de serie de Jellyfin al de TMDB. */
export function puntosDe(items: any[], series: Map<string, number>): Puntos {
  const out: Puntos = {};
  for (const e of items) {
    const pos = seg(e.UserData?.PlaybackPositionTicks), dur = seg(e.RunTimeTicks); if (pos <= 0 || dur <= 0) continue;
    let k: string, ep = "";
    if (e.Type === "Episode") {
      const id = series.get(e.SeriesId) ?? 0, t = e.ParentIndexNumber ?? -1, n = e.IndexNumber ?? -1; if (id <= 0 || t <= 0 || n <= 0) continue;
      k = `tv:${id}`; ep = `${t}x${n}`;
    } else {
      const id = tmdbDe(e); if (id <= 0) continue; k = `movie:${id}`;
    }
    const at = ms(e.UserData?.LastPlayedDate);
    if (!out[k] || at > out[k].at) out[k] = { ep, pos, dur, at };
  }
  return out;
}

const PUNTOS = "jf_puntos";
const guardados = (): Puntos => { try { return JSON.parse(leer(PUNTOS) ?? "{}"); } catch { return {}; } };

async function leerPuntos(b: string, elegidas: Biblioteca[]): Promise<Puntos> {
  const items: any[] = [];
  for (const bib of elegidas) items.push(...await todos(b, `ParentId=${bib.id}&Recursive=true&IncludeItemTypes=${bib.tipo === "movie" ? "Movie" : "Episode"}&Filters=IsResumable&Fields=ProviderIds,SeriesId&EnableUserData=true`));
  const ids = [...new Set(items.filter((e) => e.Type === "Episode").map((e) => String(e.SeriesId)))];
  const series = new Map<string, number>();
  for (let i = 0; i < ids.length; i += 50) for (const s of await todos(b, `Ids=${ids.slice(i, i + 50).join(",")}&Fields=ProviderIds`)) series.set(s.Id, tmdbDe(s));
  const puntos = puntosDe(items, series);
  escribir(PUNTOS, JSON.stringify(puntos));
  return puntos;
}

let puntosAl = 0;
/** Al abrir el diario: vuelve a leer solo lo que está a medias (como mucho una vez por minuto). Lo pendiente empezado pasa a «viendo». */
export async function puntos(): Promise<Puntos> {
  if (!listo()) return {};
  if (Date.now() - puntosAl < 60_000 || progreso.estado === "corriendo") return guardados();
  puntosAl = Date.now();
  try {
    const b = await base();
    const nuevos = await leerPuntos(b, (await bibliotecas()).filter((x) => bibliotecasElegidas().includes(x.id)));
    for (const k of Object.keys(nuevos)) {
      const [tipo, id] = k.split(":");
      const ya = db.prepare("SELECT id FROM media_items WHERE tipo = ? AND tmdb_id = ? AND estado = 'pendiente'").get(tipo, Number(id)) as { id: number } | undefined;
      if (ya) diario.cambiar(ya.id, { estado: "viendo" });
    }
    return nuevos;
  } catch { return guardados(); }
}

/** Junta películas, series y capítulos vistos en una entrada por título con id de TMDB. Los que no lo tienen se cuentan aparte. */
export function planDe(pelis: any[], series: any[], episodios: any[]): { plan: Plan[]; sinId: number } {
  const mapa = new Map<string, Plan>(); let sinId = 0;
  for (const m of pelis) {
    const id = tmdbDe(m); if (id <= 0) { sinId++; continue; }
    const p = mapa.get(`movie:${id}`) ?? { tipo: "movie" as const, tmdbId: id, titulo: m.Name ?? "", anio: m.ProductionYear ?? 0, visto: false, ultima: 0, completa: false, eps: [], fechas: {} };
    p.visto = p.visto || m.UserData?.Played === true; p.ultima = Math.max(p.ultima, ms(m.UserData?.LastPlayedDate)); mapa.set(`movie:${id}`, p);
  }
  const porSerie = new Map<string, Plan>();
  for (const s of series) {
    const id = tmdbDe(s); if (id <= 0) { sinId++; continue; }
    const p = mapa.get(`tv:${id}`) ?? { tipo: "tv" as const, tmdbId: id, titulo: s.Name ?? "", anio: s.ProductionYear ?? 0, visto: false, ultima: 0, completa: false, eps: [], fechas: {} };
    p.completa = p.completa || s.UserData?.Played === true; mapa.set(`tv:${id}`, p); porSerie.set(s.Id, p);
  }
  for (const e of episodios) {
    const p = porSerie.get(e.SeriesId); if (!p) continue;
    const t = e.ParentIndexNumber ?? -1, n = e.IndexNumber ?? -1; if (t <= 0 || n <= 0) continue; // los especiales no cuentan
    const k = `${t}x${n}`; if (!p.eps.includes(k)) p.eps.push(k);
    const f = ms(e.UserData?.LastPlayedDate); if (f > 0) { p.fechas[k] = f; p.ultima = Math.max(p.ultima, f); }
  }
  for (const p of mapa.values()) if (p.tipo === "tv") p.visto = p.eps.length > 0 || p.completa;
  return { plan: [...mapa.values()], sinId };
}

const dia = (t: number) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Madrid" });

/** Mete una entrada de Jellyfin en el diario ("nuevo" | "actualizado" | "igual"). `previa` = última fecha que dio Jellyfin la vez anterior (0 = primera vez). */
export async function aplicar(p: Plan, previa: number): Promise<"nuevo" | "actualizado" | "igual"> {
  const ya = db.prepare("SELECT id FROM media_items WHERE tipo = ? AND tmdb_id = ?").get(p.tipo, p.tmdbId) as { id: number } | undefined;
  if (!ya) {
    let meta: Partial<diario.Resultado> & { totalEps?: number } = { titulo: p.titulo, anio: p.anio };
    try { meta = await diario.detalle(p.tipo, p.tmdbId); } catch { /* sin clave de TMDB o fallo: se queda el título de Jellyfin */ }
    const total = (meta as any).totalEps ?? 0;
    let estado: diario.Estado = "pendiente", visto = 0;
    if (p.tipo === "movie") { if (p.visto) { estado = "visto"; visto = p.ultima; } }
    else if (p.eps.length > 0 || p.completa) {
      if (p.completa || (total > 0 && p.eps.length >= total)) { estado = "visto"; visto = Math.max(0, ...Object.values(p.fechas)) || p.ultima; } else estado = "viendo";
    }
    if (estado === "pendiente" && p.aMedias) estado = "viendo";
    diario.crear({ tipo: p.tipo, tmdb_id: p.tmdbId, titulo: meta.titulo || p.titulo, anio: meta.anio || p.anio, poster: meta.poster ?? null, sinopsis: meta.sinopsis ?? "", estreno: meta.estreno ?? "",
      estado, nota: 0, visto_en: estado === "visto" ? visto || Date.now() : 0, eps: p.eps, eps_fechas: p.fechas, total_eps: total });
    return "nuevo";
  }
  const it = diario.uno(ya.id)!;
  const cambios: Record<string, unknown> = {};
  if (p.tipo === "movie") {
    if ((it.estado === "pendiente" || it.estado === "viendo") && p.visto) { cambios.estado = "visto"; cambios.visto_en = p.ultima || Date.now(); }
  } else if (p.eps.length > 0) {
    const eps = [...new Set([...it.eps, ...p.eps])];
    if (eps.length !== it.eps.length) { cambios.eps = eps; cambios.eps_fechas = { ...p.fechas, ...it.eps_fechas }; if (it.estado === "pendiente") cambios.estado = "viendo"; }
  }
  if (p.aMedias && ((cambios.estado as string | undefined) ?? it.estado) === "pendiente") cambios.estado = "viendo";
  // Serie entera vista según Jellyfin (o por el total de TMDB) y aquí sigue en «viendo»: pasa a «vista» con la fecha del último capítulo
  const epsAhora = ((cambios.eps as string[] | undefined) ?? it.eps);
  const fechasAhora = (cambios.eps_fechas as Record<string, number> | undefined) ?? it.eps_fechas;
  const estadoAhora = (cambios.estado as string | undefined) ?? it.estado;
  if (p.tipo === "tv" && estadoAhora === "viendo" && (p.completa || (it.total_eps > 0 && epsAhora.length >= it.total_eps))) {
    cambios.estado = "visto"; cambios.visto_en = Math.max(0, ...Object.values(fechasAhora)) || p.ultima || Date.now();
  }
  // Repetición: ya estaba vista aquí y Jellyfin da una fecha más reciente que la de la vez anterior, de un día que no conocemos
  if (it.estado === "visto" && previa > 0 && p.ultima > previa) {
    const conocidos = new Set([...it.revistas, it.visto_en, ...Object.values(it.eps_fechas)].filter((x) => x > 0).map(dia));
    if (!conocidos.has(dia(p.ultima))) cambios.revistas = [...it.revistas, p.ultima].sort((a, b) => a - b);
  }
  if (Object.keys(cambios).length === 0) return "igual";
  diario.cambiar(ya.id, cambios);
  return "actualizado";
}

const ULTIMA = "jf_ultima";
const cargarVistas = (): Record<string, number> => { try { return JSON.parse(leer("jf_vistas") ?? "{}"); } catch { return {}; } };

export interface Progreso { estado: "libre" | "corriendo" | "listo" | "error"; hechos: number; total: number; nuevos: number; actualizados: number; sinId: number; mensaje: string; detalle: string }
let progreso: Progreso = { estado: "libre", hechos: 0, total: 0, nuevos: 0, actualizados: 0, sinId: 0, mensaje: "", detalle: "" };
export const verProgreso = () => progreso;

/** Trae todo de Jellyfin en segundo plano; el progreso se consulta con verProgreso(). */
export function traer(): Progreso {
  if (progreso.estado === "corriendo") return progreso;
  if (!listo()) { progreso = { ...progreso, estado: "error", mensaje: "Falta conectar Jellyfin y elegir bibliotecas" }; return progreso; }
  progreso = { estado: "corriendo", hechos: 0, total: 0, nuevos: 0, actualizados: 0, sinId: 0, mensaje: "Leyendo Jellyfin…", detalle: "" };
  (async () => {
    try {
      const b = await base();
      const elegidas = (await bibliotecas()).filter((x) => bibliotecasElegidas().includes(x.id));
      if (elegidas.length === 0) throw new Error("No hay bibliotecas elegidas");
      const pelis: any[] = [], series: any[] = [], episodios: any[] = [];
      for (const bib of elegidas) {
        if (bib.tipo === "movie") pelis.push(...await todos(b, `ParentId=${bib.id}&Recursive=true&IncludeItemTypes=Movie&Fields=ProviderIds&EnableUserData=true`));
        else {
          series.push(...await todos(b, `ParentId=${bib.id}&Recursive=true&IncludeItemTypes=Series&Fields=ProviderIds&EnableUserData=true`));
          episodios.push(...await todos(b, `ParentId=${bib.id}&Recursive=true&IncludeItemTypes=Episode&IsPlayed=true&Fields=SeriesId&EnableUserData=true`));
        }
      }
      const { plan, sinId } = planDe(pelis, series, episodios);
      const aMedias = await leerPuntos(b, elegidas);
      for (const p of plan) p.aMedias = aMedias[`${p.tipo}:${p.tmdbId}`] !== undefined;
      puntosAl = Date.now();
      const vistas = cargarVistas(), nuevasVistas = { ...vistas };
      progreso.total = plan.length; progreso.sinId = sinId; progreso.mensaje = "Añadiendo al diario…";
      progreso.detalle = `Jellyfin: ${plan.filter((p) => p.tipo === "movie").length} películas y ${plan.filter((p) => p.tipo === "tv").length} series con id de TMDB; ${plan.filter((p) => p.visto).length} con algo visto.`;
      let errores = 0, primero = "", i = 0;
      const obrero = async () => {
        while (i < plan.length) {
          const p = plan[i++], k = `${p.tipo}:${p.tmdbId}`;
          try { const r = await aplicar(p, vistas[k] ?? 0); if (r === "nuevo") progreso.nuevos++; else if (r === "actualizado") progreso.actualizados++; }
          catch (e) { errores++; if (!primero) primero = `${p.titulo}: ${(e as Error).message}`; }
          if (p.ultima > 0) nuevasVistas[k] = p.ultima;
          progreso.hechos++;
        }
      };
      await Promise.all([obrero(), obrero(), obrero(), obrero()]);
      escribir("jf_vistas", JSON.stringify(nuevasVistas));
      if (errores) progreso.detalle += ` Con error: ${errores} (primero: ${primero}).`;
      progreso.estado = "listo"; progreso.mensaje = ""; escribir(ULTIMA, String(Date.now()));
    } catch (e) { progreso.estado = "error"; progreso.mensaje = e instanceof Error ? e.message : String(e); }
  })();
  return progreso;
}

/** Sincronización automática: cada 6 horas, si hay Jellyfin listo y el automático está activo. */
export const SEIS_HORAS = 6 * 3600 * 1000;
export function iniciarAuto() {
  const vuelta = () => { if ((leer("jf_auto") ?? "1") === "1" && listo() && Date.now() - Number(leer(ULTIMA) ?? 0) > SEIS_HORAS - 60_000) traer(); };
  setTimeout(vuelta, 45_000).unref?.();
  setInterval(vuelta, 30 * 60 * 1000).unref?.();
}
