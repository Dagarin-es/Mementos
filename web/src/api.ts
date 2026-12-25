// Llamadas al servidor. Todas llevan la cabecera X-Mementos (el servidor rechaza las que no la traen).
import type { Datos } from "./mementos/calculo";
export interface Podcast {
  id: number; feed_url: string; title: string; author: string | null; image_url: string | null;
  last_error: string | null; nuevos: number; in_news: number; latest: number | null;
  description: string | null; total: number; sin_escuchar: number;
  /** Media de las notas de sus episodios valorados (null si ninguno) y cuántos son. */
  nota_media?: number | null; valorados?: number;
}
export interface PodcastDetail extends Podcast {
  link: string | null; refreshed_at: number | null; listas: number[];
}
export interface Episode {
  id: number; podcast_id: number; title: string; description: string | null; pub_date: number;
  audio_url: string; image_url: string | null; duration_sec: number; has_chapters: number;
  position_ms: number; played: number; liked?: number; /** Tu nota de 1 a 10 (0 = sin nota). */ rating?: number; updated_at: number; is_new: number;
  /** Cuándo se escuchó entero (0 = no consta; marcar a mano no la guarda). */
  listened_at?: number; has_transcript?: number;
  podcast_title?: string; podcast_image?: string | null;
}
export interface InfoEpisodio {
  id: number; podcast_id: number; title: string; description: string | null; pub_date: number; duration_sec: number;
  listened_at: number; played: number; rating?: number; tags_json: string | null; podcast_title: string; podcast_author: string | null;
  podcast_description: string | null; feed_url: string; podcast_tags: string | null;
}
export interface InfoPodcast { id: number; title: string; author: string | null; description: string | null; feed_url: string; link: string | null; tags_json: string | null }
export interface Etiqueta { name: string; attrs: Record<string, string>; text: string; children: Etiqueta[] }
export interface Tags2 { tags: Etiqueta[]; info: Record<string, string | string[]> }
export interface Letra { lineas: { startMs: number; text: string }[]; sincronizada: boolean; origen: string }
export interface LineaTranscripcion { startMs: number; speaker: string | null; text: string }
export interface Chapter { startMs: number; title: string; imageUrl: string | null; url: string | null }
export interface Hallazgo { title: string; author: string | null; feedUrl: string; imageUrl: string | null; fuente: string }
export interface Lista { id: number; name: string; podcasts: number[] }
export interface Estadisticas { hoy_ms: number; semana_ms: number; total_ms: number; terminados_semana: number; terminados_total: number }
export type FormatoAudio = "original" | "mp3" | "opus" | "aac";
export interface MusicaCfg {
  urlLocal: string; urlExterna: string; usuario: string; certPropio: boolean; timeoutSeg: number; scrobble: boolean;
  formatoWifi: FormatoAudio; kbpsWifi: number; formatoDatos: FormatoAudio; kbpsDatos: number;
}
export interface ResultadoPing {
  etiqueta: string; url: string; ok: boolean; servidor?: string; versionApi?: string; versionServidor?: string;
  openSubsonic?: boolean; error?: string; ms: number;
}
export interface Cancion { id: string; titulo: string; artista: string; album: string; albumId: string | null; pista: number; anio: number; segundos: number; caratula: string | null }
export interface ColaMusica { at: number; canciones: Cancion[]; idx: number; pos: number }
export interface EstadoHistorial { enMarcha: boolean; paso: string; nuevas?: number; total?: number; sinCancion?: number; error?: string }
export interface AlbumM { id: string; nombre: string; artista: string; artistaId: string | null; anio: number; creado?: string; caratula: string | null; canciones: number; segundos: number }
export interface ArtistaM { id: string; nombre: string; caratula: string | null; albumes: number }
export interface ListaM { id: string; nombre: string; canciones: number; segundos: number; caratula: string | null }
export interface NotaMusica { song_id: string; rating: number; title: string; artist: string; album: string; album_id: string | null; cover: string | null; seconds: number }
export type TipoMedia = "tv" | "movie" | "book";
export type EstadoMedia = "pendiente" | "viendo" | "visto" | "dejada";
export interface InfoSerie { temporadas: number; proxima: string; proximaT: number; proximaE: number; enEmision: boolean; capsPorTemporada: Record<string, number>; prevista?: boolean; posters?: Record<string, string> }
export interface ItemDiario {
  id: number; tipo: TipoMedia; tmdb_id: number; titulo: string; anio: number; poster: string | null; sinopsis: string;
  estado: EstadoMedia; nota: number; comentario: string; visto_en: number; eps: string[]; total_eps: number;
  liked: boolean; estreno: string; eps_fechas: Record<string, number>; revistas: number[]; autor?: string; ext_id?: string;
}
export interface ResultadoLibro { extId: string; titulo: string; autor: string; anio: number; poster: string | null; sinopsis: string; isbn: string; paginas: number }
export interface ResultadoDisco { id: string; titulo: string; artista: string; anio: number; tipo: string; caratula: string }
export interface AjustesCalibre { url: string; urlFuera: string; usuario: string; tieneClave: boolean; auto: number; ultima: number; ultimoDetalle: string }
export interface ResultadoTmdb { tmdbId: number; tipo: TipoMedia; titulo: string; anio: number; poster: string | null; sinopsis: string; estreno: string }
export interface EstadoTrakt { tieneApp: boolean; conectado: boolean; usuario: string; ultima?: number; envio?: string }
export interface CodigoTrakt { device_code: string; user_code: string; verification_url: string; interval: number; expires_in: number }
export interface EstadoJellyfin { urlCasa: string; urlFuera: string; tieneClave: boolean; usuarioId: string; usuarioNombre: string; bibliotecas: string[]; auto: boolean; ultima: number }
export interface BibliotecaJellyfin { id: string; nombre: string; tipo: "movie" | "tv" }
export interface ProgresoTrakt { estado: "libre" | "corriendo" | "listo" | "error"; hechos: number; total: number; nuevos: number; actualizados: number; sinId: number; mensaje: string; detalle?: string }
export interface DetalleTmdb extends ResultadoTmdb { temporadas: { n: number; capitulos: number; nombre: string; poster?: string | null }[]; totalEps: number }
export interface CapituloTmdb { n: number; titulo: string; fecha: string }
export interface Plataforma { nombre: string; logo: string | null }
export interface DondeVer { link: string; suscripcion: Plataforma[]; alquiler: Plataforma[]; compra: Plataforma[] }
export interface CapituloInfo { t: number; e: number; titulo: string; sinopsis: string; fecha: string; duracion: number; imagen: string | null; nota: number }
export interface Estreno { id: number; tipo: TipoMedia; titulo: string; poster: string | null; fecha: string; detalle: string; origen: "serie" | "pendiente" }
export interface Escuchas {
  podcasts: { id: number; titulo: string; podcast: string; at: number; imagen: string | null }[];
  musica: { id: string; titulo: string; artista: string; album: string; at: number }[];
}
export interface AjustesCopia { frecuencia: number; hora: number; dia: number; carpeta: string; ultima: number; ultimoError: string }
export interface Contadores { novedades: number; listas: Record<number, number>; podcasts: Record<number, number>; sinEscuchar: number; sinEscucharListas: Record<number, number> }

export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message); }
}

export interface SubidaTrakt { estado: "libre" | "corriendo" | "listo" | "error"; hechos: number; total: number; mensaje: string }

let onUnauthorized: () => void = () => {};
export function setUnauthorizedHandler(fn: () => void) { onUnauthorized = fn; }

async function call<T>(method: string, url: string, body?: unknown, opts: RequestInit = {}): Promise<T> {
  const res = await fetch(url, {
    method,
    headers: { "X-Mementos": "1", ...(body !== undefined ? { "Content-Type": "application/json" } : {}) },
    body: body !== undefined ? JSON.stringify(body) : undefined,
    credentials: "same-origin",
    ...opts,
  });
  const data = res.headers.get("content-type")?.includes("json") ? await res.json() : null;
  if (!res.ok) {
    if (res.status === 401 && url !== "/api/login") onUnauthorized();
    throw new ApiError(res.status, data?.error ?? `Error ${res.status}`);
  }
  return data as T;
}

export const api = {
  version: () => call<{ version: string; usuarios: boolean }>("GET", "/api/version"),
  sesion: () => call<{ usuario: string; version: string }>("GET", "/api/sesion"),
  login: (usuario: string, clave: string) => call("POST", "/api/login", { usuario, clave }),
  logout: () => call("POST", "/api/logout"),
  cambiarClave: (actual: string, nueva: string) => call("POST", "/api/clave", { actual, nueva }),

  podcasts: (lista?: number) => call<Podcast[]>("GET", `/api/podcasts${lista ? `?lista=${lista}` : ""}`),
  podcast: (id: number) => call<PodcastDetail>("GET", `/api/podcasts/${id}`),
  buscar: (q: string) => call<Hallazgo[]>("GET", `/api/buscar?q=${encodeURIComponent(q)}`),
  anadir: (url: string) => call<Podcast>("POST", "/api/podcasts", { url }),
  quitar: (id: number) => call("DELETE", `/api/podcasts/${id}`),
  refrescar: (id: number) => call("POST", `/api/podcasts/${id}/refrescar`),
  refrescarTodo: () => call<{ fallidos: { title: string; error: string }[] }>("POST", "/api/refrescar"),
  listasDePodcast: (id: number, listas: number[]) => call("PUT", `/api/podcasts/${id}/listas`, { listas }),
  episodios: (id: number) => call<Episode[]>("GET", `/api/podcasts/${id}/episodios`),
  enNovedades: (id: number, novedades: boolean) => call("PATCH", `/api/podcasts/${id}`, { novedades }),
  todoEscuchado: (id: number) => call("POST", `/api/podcasts/${id}/escuchado`),

  novedades: (lista?: number) => call<Episode[]>("GET", `/api/novedades${lista ? `?lista=${lista}` : ""}`),
  vaciarNovedades: (lista?: number) => call("POST", `/api/novedades/vaciar${lista ? `?lista=${lista}` : ""}`),
  quitarNovedad: (id: number) => call("DELETE", `/api/episodios/${id}/novedad`),
  contadores: () => call<Contadores>("GET", "/api/contadores"),

  corazones: () => call<Episode[]>("GET", "/api/corazones"),
  corazon: (id: number, si: boolean) => call("PUT", `/api/episodios/${id}/corazon`, { si }),
  notaEpisodio: (id: number, nota: number) => call("PUT", `/api/episodios/${id}/nota`, { nota }),
  ocultarContinuar: (id: number) => call("POST", `/api/episodios/${id}/ocultar-continuar`, {}),
  continuar: () => call<Episode[]>("GET", "/api/continuar"),
  infoEpisodio: (id: number) => call<InfoEpisodio>("GET", `/api/episodios/${id}/info`),
  infoPodcast: (id: number) => call<InfoPodcast>("GET", `/api/podcasts/${id}/info`),
  transcripcion: (id: number) => call<LineaTranscripcion[]>("GET", `/api/episodios/${id}/transcripcion`),
  copia: () => call<Record<string, unknown>>("GET", "/api/copia"),
  importarCopia: (copia: unknown) => call<{ podcasts: number; episodios: number; fallidos: string[] }>("POST", "/api/copia", copia),
  cola: (datos: { at: number; items: { id: number }[] }) => call<{ at: number; episodios: Episode[] }>("POST", "/api/cola", datos),
  colaMusica: (datos: ColaMusica) => call<ColaMusica>("POST", "/api/cola/musica", datos),
  historialNavidrome: (importar = false) => call<EstadoHistorial>(importar ? "POST" : "GET", "/api/navidrome/historial", importar ? {} : undefined),
  episodio: (id: number) => call<Episode>("GET", `/api/episodios/${id}`),
  capitulos: (id: number) => call<Chapter[]>("GET", `/api/episodios/${id}/capitulos`),
  progreso: (id: number, posicion_ms: number, escuchado?: boolean, keepalive = false, extra: { escuchado_ms?: number; terminado?: boolean } = {}) =>
    call("PUT", `/api/episodios/${id}/progreso`, { posicion_ms, escuchado, ...extra }, { keepalive }),
  estadisticas: () => call<Estadisticas>("GET", "/api/estadisticas"),
  ponerNota: (dia: string, texto: string) => call("PUT", `/api/notas/${dia}`, { texto }),
  mementos: (desde: number, hasta: number) => call<Datos>("GET", `/api/mementos/datos?desde=${desde}&hasta=${hasta}`),
  musica: () => call<MusicaCfg & { tienePassword: boolean }>("GET", "/api/musica"),
  guardarMusica: (c: MusicaCfg & { password?: string }) => call<MusicaCfg & { tienePassword: boolean }>("PUT", "/api/musica", c),
  /** Lectura de la biblioteca de música: el servidor de Mementos pregunta al servidor de música. */
  sub: async (metodo: string, params: Record<string, string | number | (string | number)[]> = {}) => {
    const q = new URLSearchParams();
    for (const [k, v] of Object.entries(params)) for (const x of Array.isArray(v) ? v : [v]) q.append(k, String(x));
    const r = await call<{ "subsonic-response": Record<string, any> }>("GET", `/api/musica/rest/${metodo}?${q}`);
    const resp = r["subsonic-response"];
    if (resp.status !== "ok") throw new Error(resp.error?.message ?? "Error del servidor de música");
    return resp;
  },
  escucha: (c: { id: string; title: string; artist: string; album: string; ms: number; reproduccion: boolean }) => call("POST", "/api/musica/escucha", c, { keepalive: true }),
  tmdb: () => call<{ tieneClave: boolean }>("GET", "/api/tmdb"),
  tmdbClave: (clave: string) => call<{ tieneClave: boolean }>("PUT", "/api/tmdb", { clave }),
  tmdbBuscar: (q: string, tipo: TipoMedia) => call<ResultadoTmdb[]>("GET", `/api/tmdb/buscar?tipo=${tipo}&q=${encodeURIComponent(q)}`),
  tmdbDetalle: (tipo: TipoMedia, id: number) => call<DetalleTmdb>("GET", `/api/tmdb/${tipo}/${id}`),
  tmdbTemporadaInfo: (id: number, n: number) => call<{ nombre: string; sinopsis: string; fecha: string; poster: string | null; capitulos: number }>("GET", `/api/tmdb/tv/${id}/temporada/${n}/info`),
  tmdbTemporada: (id: number, n: number) => call<CapituloTmdb[]>("GET", `/api/tmdb/tv/${id}/temporada/${n}`),
  librosBuscar: (q: string) => call<{ resultados: ResultadoLibro[]; aviso: string }>("GET", `/api/libros/buscar?q=${encodeURIComponent(q)}`),
  discosFuera: (q: string) => call<ResultadoDisco[]>("GET", `/api/fuera/discos?q=${encodeURIComponent(q)}`),
  calibre: () => call<AjustesCalibre>("GET", "/api/libros/calibre"),
  calibreGuardar: (b: Partial<{ url: string; url_fuera: string; usuario: string; clave: string; auto: number }>) => call<AjustesCalibre>("PUT", "/api/libros/calibre", b),
  calibreImportar: () => call<{ total: number; nuevos: number; existentes: number; avisos: string[] }>("POST", "/api/libros/calibre/importar", {}),
  googleBooks: () => call<{ tieneClave: boolean }>("GET", "/api/libros/google"),
  googleBooksClave: (clave: string) => call<{ tieneClave: boolean }>("PUT", "/api/libros/google", { clave }),
  diarioTodo: () => call<ItemDiario[]>("GET", "/api/diario"),
  dondeVer: (tipo: TipoMedia, id: number) => call<DondeVer>("GET", `/api/tmdb/${tipo}/${id}/donde`),
  capitulo: (id: number, t: number, e: number) => call<CapituloInfo>("GET", `/api/tmdb/tv/${id}/temporada/${t}/capitulo/${e}`),
  estrenos: () => call<Estreno[]>("GET", "/api/diario/estrenos"),
  escuchas: () => call<Escuchas>("GET", "/api/escuchas"),
  caratulasEscuchas: (desde: number, hasta: number) => call<Record<string, string>>("GET", `/api/escuchas/caratulas?desde=${desde}&hasta=${hasta}`),
  traktSubirTodo: () => call<SubidaTrakt>("POST", "/api/exportar/trakt", {}),
  traktSubida: () => call<SubidaTrakt>("GET", "/api/exportar/trakt/estado"),
  copiaAuto: () => call<AjustesCopia>("GET", "/api/copia/auto"),
  copiaAutoGuardar: (b: Partial<{ frecuencia: number; hora: number; dia: number; carpeta: string }>) => call<AjustesCopia>("PUT", "/api/copia/auto", b),
  copiaAutoAhora: () => call<AjustesCopia & { fichero: string }>("POST", "/api/copia/auto/ahora"),
  buscarLocal: (q: string) => call<{ podcasts: { id: number; title: string; image_url: string | null }[]; episodios: { id: number; podcast_id: number; title: string; podcast: string; image_url: string | null }[] }>("GET", `/api/buscar-local?q=${encodeURIComponent(q)}`),
  diario: (tipo: TipoMedia) => call<ItemDiario[]>("GET", `/api/diario?tipo=${tipo}`),
  diarioNuevo: (b: Partial<ItemDiario>) => call<ItemDiario>("POST", "/api/diario", b),
  diarioCambiar: (id: number, b: Partial<ItemDiario>) => call<ItemDiario>("PUT", `/api/diario/${id}`, b),
  trakt: () => call<EstadoTrakt>("GET", "/api/trakt"),
  importarSpotify: async (zip: File, confirmar: boolean): Promise<ResumenSpotify> => {
    const r = await fetch(`/api/spotify/importar${confirmar ? "?confirmar=1" : ""}`, { method: "POST", credentials: "same-origin", headers: { "Content-Type": "application/zip", "x-mementos": "1" }, body: zip });
    const j = await r.json().catch(() => ({}));
    if (!r.ok) throw new Error((j as { error?: string; message?: string }).error ?? (j as { message?: string }).message ?? `Error ${r.status}`);
    return j as ResumenSpotify;
  },
  jellyfinPuntos: () => call<Record<string, PuntoJf>>("GET", "/api/jellyfin/puntos"),
  infoSeries: () => call<Record<number, InfoSerie>>("GET", "/api/diario/info-series"),
  traktApp: (client_id: string, client_secret: string) => call<EstadoTrakt>("PUT", "/api/trakt", { client_id, client_secret }),
  traktCodigo: () => call<CodigoTrakt>("POST", "/api/trakt/codigo"),
  traktSondear: (device_code: string) => call<{ estado: "pendiente" | "ok" | "caducado" | "denegado"; usuario?: string }>("POST", "/api/trakt/sondear", { device_code }),
  traktDesconectar: () => call<EstadoTrakt>("DELETE", "/api/trakt/sesion"),
  traktTraer: () => call<ProgresoTrakt>("POST", "/api/trakt/traer"),
  traktComprobar: (q: string) => call<string[]>("GET", `/api/trakt/comprobar?q=${encodeURIComponent(q)}`),
  traktProgreso: () => call<ProgresoTrakt>("GET", "/api/trakt/progreso"),
  jellyfin: () => call<EstadoJellyfin>("GET", "/api/jellyfin"),
  jellyfinGuardar: (b: Partial<{ urlCasa: string; urlFuera: string; clave: string; usuarioId: string; usuarioNombre: string; bibliotecas: string[]; auto: boolean }>) => call<EstadoJellyfin>("PUT", "/api/jellyfin", b),
  jellyfinUsuarios: () => call<{ id: string; nombre: string }[]>("GET", "/api/jellyfin/usuarios"),
  jellyfinBibliotecas: () => call<BibliotecaJellyfin[]>("GET", "/api/jellyfin/bibliotecas"),
  jellyfinTraer: () => call<ProgresoTrakt>("POST", "/api/jellyfin/traer"),
  jellyfinProgreso: () => call<ProgresoTrakt>("GET", "/api/jellyfin/progreso"),
  diarioBorrar: (id: number) => call<{ ok: boolean }>("DELETE", `/api/diario/${id}`),
  notasMusica: (min = 1) => call<NotaMusica[]>("GET", `/api/musica/notas?min=${min}`),
  notaCancion: (c: { id: string; nota: number; titulo?: string; artista?: string; album?: string; albumId?: string | null; caratula?: string | null; segundos?: number }) =>
    call<{ ok: boolean; navidrome: boolean }>("PUT", "/api/musica/nota", c),
  estadisticaCancion: (id: string) => call<{ plays: number; last_played: number; listened_ms: number } | null>("GET", `/api/musica/estadisticas?id=${encodeURIComponent(id)}`),
  estadisticasMusica: () => call<{ reproducciones: number; tiempo_ms: number; canciones: number; top: { song_id: string; title: string; artist: string; plays: number }[] }>("GET", "/api/musica/estadisticas"),
  subirCaratulaLista: async (id: string, png: Blob) => {
    const r = await fetch(`/api/musica/caratula/${encodeURIComponent(id)}`, { method: "POST", headers: { "content-type": "image/png", "X-Mementos": "1" }, body: png, credentials: "same-origin" });
    const j = await r.json().catch(() => ({}));
    if (!r.ok) throw new Error(j.error ?? j.message ?? `Error ${r.status}`);
    return j as { ok: boolean; texto: string };
  },
  letra: (c: Cancion) => call<Letra | null>("GET", `/api/musica/letra?${new URLSearchParams({ id: c.id, titulo: c.titulo, artista: c.artista, album: c.album, segundos: String(c.segundos) })}`),
  probarMusica: (c: MusicaCfg & { password?: string }) => call<ResultadoPing[]>("POST", "/api/musica/probar", c),

  listas: () => call<Lista[]>("GET", "/api/listas"),
  crearLista: (nombre: string) => call<{ id: number }>("POST", "/api/listas", { nombre }),
  renombrarLista: (id: number, nombre: string) => call("PATCH", `/api/listas/${id}`, { nombre }),
  borrarLista: (id: number) => call("DELETE", `/api/listas/${id}`),
  podcastsDeLista: (id: number, podcasts: number[]) => call("PUT", `/api/listas/${id}/podcasts`, { podcasts }),

  importarOpml: (texto: string, lista?: string) =>
    call<{ añadidos: number; fallidos: { url: string; titulo: string | null; error: string }[] }>("POST", "/api/opml", { texto, lista }),
};

export const fecha = (ms: number) =>
  ms ? new Date(ms).toLocaleDateString("es-ES", { day: "numeric", month: "short", year: "numeric" }) : "";

export function duracion(sec: number): string {
  sec = Math.max(0, Math.floor(sec));
  const h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), s = sec % 60;
  return h ? `${h}:${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}` : `${m}:${String(s).padStart(2, "0")}`;
}

export function duracionLarga(sec: number): string {
  if (!sec) return "";
  const h = Math.floor(sec / 3600), m = Math.round((sec % 3600) / 60);
  return h ? `${h} h ${m} min` : `${m} min`;
}

/** Por dónde va lo que está a medias en Jellyfin (clave «tv:123» o «movie:456»). */
export interface PuntoJf { ep: string; pos: number; dur: number; at: number }

export interface ResumenSpotify { canciones: number; desde: number; hasta: number; ya: number; nuevas?: number }
