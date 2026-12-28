// Reproductor: un único <audio> para toda la web. Cola = episodios del podcast desde el elegido hacia los más nuevos,
// o la lista de Novedades tal como se ve.
import { useSyncExternalStore } from "react";
import { api, type Cancion, type Chapter, type Episode, type ColaMusica } from "./api";
import { ponerNotaCancion } from "./notas";
import { saltarA, sinActual } from "./cola";

export interface PlayerState {
  episode: Episode | null;
  podcastImage: string | null;
  podcastTitle: string;
  queue: Episode[];
  index: number;
  chapters: Chapter[];
  playing: boolean;
  loading: boolean;
  time: number;
  duration: number;
  rate: number;
  error: string | null;
  /** Segundos que faltan para apagar (temporizador para dormir); null = sin temporizador. */
  sleepLeft: number | null;
  /** Modo aleatorio: al acabar una canción suena otra al azar de las que quedan. */
  shuffle: boolean;
}

const audio = new Audio();
audio.preload = "metadata";

let state: PlayerState = {
  episode: null, podcastImage: null, podcastTitle: "", queue: [], index: 0, chapters: [],
  playing: false, loading: false, time: 0, duration: 0, rate: Number(localStorage.getItem("velocidad") ?? 1) || 1, error: null, sleepLeft: null, shuffle: false,
};
const listeners = new Set<() => void>();
const set = (patch: Partial<PlayerState>) => {
  state = { ...state, ...patch };
  listeners.forEach((l) => l());
};
export const estadoActual = () => state;
export const usePlayer = () => useSyncExternalStore((l) => (listeners.add(l), () => listeners.delete(l)), () => state);

/** Avisos a las pantallas (p. ej. para refrescar el progreso de la lista de episodios). */
const changeListeners = new Set<() => void>();
export const onProgressSaved = (fn: () => void) => (changeListeners.add(fn), () => { changeListeners.delete(fn); });

export function currentChapter(s: PlayerState): Chapter | null {
  let c: Chapter | null = null;
  for (const ch of s.chapters) if (ch.startMs <= s.time * 1000 + 250) c = ch;
  return c;
}

export function artwork(s: PlayerState): string | null {
  return currentChapter(s)?.imageUrl ?? s.episode?.image_url ?? s.podcastImage;
}

// Tiempo escuchado de verdad (para las estadísticas): se va sumando mientras suena y se manda al guardar.
let playingSince: number | null = null;
let listenedMs = 0;
function tick(stillPlaying: boolean) {
  const now = performance.now();
  if (playingSince !== null) {
    const d = now - playingSince;
    if (d > 0 && d < 60_000) listenedMs += d; // un salto mayor (equipo dormido) no cuenta
  }
  playingSince = stillPlaying ? now : null;
}

/** Por dónde seguir (segundos). Lo ya escuchado también guarda el punto si se está oyendo otra vez; los últimos 30 s, no. */
export const puntoSeg = (e: Episode) => (!e.played || !e.duration_sec || e.position_ms < e.duration_sec * 1000 - 30_000 ? e.position_ms / 1000 : 0);

let lastSaved = 0;
/** En esta pestaña se ha escuchado o movido algo desde la última vez que se guardó. */
let movido = false;
/** El punto puede haber cambiado en el móvil: si aquí aún no se ha avanzado, se toma el del servidor. */
async function refrescarPosicion() {
  const ep = state.episode;
  if (!ep || ep.id < 0) return;
  const desde = audio.currentTime;
  try {
    const e = await api.episodio(ep.id);
    if (state.episode?.id !== ep.id || Math.abs(audio.currentTime - desde) > 8) return;
    const pos = puntoSeg(e);
    ep.position_ms = e.position_ms; ep.played = e.played;
    if (pos > 0 && Math.abs(audio.currentTime - pos) > 5 && audio.readyState > 0) { audio.currentTime = pos; set({ time: pos }); }
  } catch { /* sin conexión: se queda como está */ }
}
document.addEventListener("visibilitychange", () => { if (!document.hidden && audio.paused) void refrescarPosicion(); });
/** `terminado`: escuchado hasta el final (cuenta en las estadísticas; marcar a mano no). */
function save(force = false, played?: boolean, terminado = false) {
  const ep = state.episode;
  if (!ep || ep.id < 0) return; // las canciones no guardan posición
  // Sin haber sonado ni movido nada aquí no se guarda: pisaría el punto que venga del móvil
  if (!movido && !played) return;
  const now = Date.now();
  if (!force && now - lastSaved < 15_000) return;
  lastSaved = now;
  movido = !audio.paused;
  tick(!audio.paused);
  const escuchado_ms = Math.round(listenedMs);
  listenedMs = 0;
  const pos = played ? 0 : Math.round(audio.currentTime * 1000);
  api.progreso(ep.id, pos, played, true, { escuchado_ms, terminado: terminado || undefined })
    .then(() => changeListeners.forEach((f) => f()), () => {});
}

/** Empieza a escuchar `ep`. `list` son los episodios del podcast (en cualquier orden). */
/** `desde` (segundos): empezar en ese punto (p. ej. un capítulo) en lugar de donde se dejó. */
export async function play(ep: Episode, list: Episode[], podcastTitle: string, podcastImage: string | null, desde?: number) {
  // Si ya es el que está cargado, no se recarga: solo se sigue (o se salta al punto pedido)
  if (state.episode?.id === ep.id) { if (desde !== undefined) audio.currentTime = desde; void audio.play().catch(() => {}); return; }
  if (conCola({ ...ep, podcast_title: ep.podcast_title ?? podcastTitle, podcast_image: ep.podcast_image ?? podcastImage }, desde)) return;
  const queue = [...list].filter((e) => e.pub_date >= ep.pub_date).sort((a, b) => a.pub_date - b.pub_date || a.id - b.id);
  let index = queue.findIndex((e) => e.id === ep.id);
  if (index < 0) { queue.unshift(ep); index = 0; }
  load(queue, index, podcastTitle, podcastImage, true, desde);
}

/**
 * Empieza `ep` con `lista` como cola, en ese orden (p. ej. Novedades tal como se ven): al terminar suena el siguiente de
 * esa lista, sea del podcast que sea.
 */
export function playQueue(ep: Episode, lista: Episode[], desde?: number) {
  // Si ya es el que está cargado, no se recarga: solo se sigue (o se salta al punto pedido)
  if (state.episode?.id === ep.id) { if (desde !== undefined) audio.currentTime = desde; void audio.play().catch(() => {}); return; }
  if (conCola(ep, desde)) return;
  const queue = lista.some((e) => e.id === ep.id) ? [...lista] : [ep];
  load(queue, queue.findIndex((e) => e.id === ep.id), ep.podcast_title ?? "", ep.podcast_image ?? null, true, desde);
}

/**
 * «Reproducir» desde la vista previa: si suena otra cosa, el nuevo suena ya y lo anterior queda justo detrás (en su punto) con su cola después;
 * si no suena nada, empieza normal (con `lista` como cola si viene de Novedades o Corazones).
 */
export function playKeeping(ep: Episode, lista: Episode[] = [], desde?: number) {
  if (conCola(ep, desde)) return;
  return void playQueue(ep, lista.length > 1 ? lista : [ep], desde);
}

/** Lo que se avisa al usuario (lo pone la aplicación). */
let avisar: (t: string) => void = () => {};
export const alAvisar = (f: (t: string) => void) => { avisar = f; };
export { avisar };
/** Pide abrir el reproductor grande (lo atiende PlayerBar). */
export const abrirReproductor = () => { window.dispatchEvent(new Event("mementos-reproductor")); };
/** Suena ya (desde el diario), sin perder ninguna cola: lo que sonaba pasa al final de la suya. */
export function sonarAhora(ep: Episode) {
  const cur = state.episode;
  if (cur?.id === ep.id) return void audio.play().catch(() => {});
  if (cur) { save(true); audio.pause(); }
  // De canción a episodio: la cola de música queda guardada y se trae la de pódcast
  if (cur && cur.id < 0 && ep.id > 0) {
    return void api.cola({ at: 0, items: [] }).then((r) => r.episodios, () => [] as Episode[])
      .then((eps) => load([ep, ...eps.filter((e) => e.id !== ep.id)], 0, ep.podcast_title ?? "", ep.podcast_image ?? null, true));
  }
  if (cur && cur.id > 0 && ep.id < 0) {
    let g: Cancion[] = [];
    try { const m = JSON.parse(localStorage.getItem(CLAVE_MUSICA) ?? "null"); g = m?.cola.slice(m.indice) ?? []; } catch { /* sin almacenamiento */ }
    const resto = g.map(cancionAEpisodio).filter((e) => e.id !== ep.id);
    set({ shuffle: false });
    return void load([ep, ...resto], 0, "", null, true);
  }
  playQueue(ep, [ep]);
}

/**
 * Habiendo algo cargado, tocar un episodio nunca sustituye la cola: si ya está, se salta a él; si no y suena algo, se añade
 * al final; si está en pausa, suena el tocado y lo anterior pasa al final. `false` = no había nada (o es el que está).
 */
function conCola(ep: Episode, desde?: number): boolean {
  const cur = state.episode;
  if (!cur || cur.id === ep.id) return false;
  // Con música sonando, un episodio va a la cola de podcasts, no a la de música
  if (cur.id < 0 && ep.id > 0 && !audio.paused) { void aColaDePodcasts(ep, false); return true; }
  const k = state.queue.findIndex((e, i) => i > state.index && e.id === ep.id);
  if (k >= 0) { playQueueAt(k - state.index - 1); if (desde !== undefined) seek(desde); return true; }
  // Si había quedado por detrás (ya no se ve en la cola), se trata como uno nuevo
  const limpia = state.queue.filter((e) => e.id !== ep.id);
  const i = limpia.findIndex((e) => e.id === cur.id);
  if (!audio.paused) {
    set({ queue: [...limpia, ep], index: i });
    avisar("Añadido a la cola");
    return true;
  }
  save(true);
  const anterior = { ...cur, position_ms: Math.round(audio.currentTime * 1000) };
  const q = [...limpia];
  q.splice(i, 1, ep);
  if (!anterior.played) q.push(anterior);
  load(q, i, ep.podcast_title ?? "", ep.podcast_image ?? null, true, desde);
  return true;
}

// ── Podcasts y música no se mezclan: lo que es de la otra va a su cola guardada ──

/** Añade un episodio a la cola de podcasts compartida: al final o, con `aContinuacion`, justo tras el primero. */
async function aColaDePodcasts(ep: Episode, aContinuacion: boolean) {
  try {
    const actual = (await api.cola({ at: 0, items: [] })).episodios.map((e) => e.id).filter((id) => id !== ep.id);
    const ids = aContinuacion && actual.length ? [actual[0], ep.id, ...actual.slice(1)] : [...actual, ep.id];
    const at = Date.now();
    await api.cola({ at, items: ids.map((id) => ({ id })) });
    marcarCola(ids.join(","), at);
    avisar("Añadido a la cola de podcasts");
  } catch { avisar("No se ha podido añadir a la cola"); }
}
/** Con un podcast cargado, las canciones van a la cola de música guardada. `false` = no hacía falta. */
function aColaDeMusica(canciones: Cancion[], aContinuacion: boolean): boolean {
  if (!state.episode || state.episode.id < 0) return false;
  let g: { cola: Cancion[]; indice: number; t: number } = { cola: [], indice: 0, t: 0 };
  try { g = JSON.parse(localStorage.getItem(CLAVE_MUSICA) ?? "null") ?? g; } catch { /* sin almacenamiento */ }
  const antes = g.cola.slice(g.indice);
  const cola = aContinuacion ? [...antes.slice(0, 1), ...canciones, ...antes.slice(1)] : [...antes, ...canciones];
  try { localStorage.setItem(CLAVE_MUSICA, JSON.stringify({ at: Date.now(), cola, indice: 0, t: antes.length ? g.t : 0, shuffle: false })); } catch { /* sin almacenamiento */ }
  void api.colaMusica({ at: Date.now(), canciones: cola, idx: 0, pos: antes.length ? Math.round(g.t * 1000) : 0 }).catch(() => {});
  avisar("Añadido a la cola de música");
  return true;
}

// ── Novedades → En cola: lo que llega a Novedades se añade solo al final de la cola. Nada se quita solo. ──
const leerIds = (k: string): number[] => { try { return JSON.parse(localStorage.getItem(k) ?? "[]"); } catch { return []; } };
const guardarIds = (k: string, v: number[]) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* sin almacenamiento */ } };
/**
 * Todo lo que entra en Novedades va al final de la cola de pódcast. `eps` = las Novedades completas (todas las listas). Un episodio
 * solo se da por hecho cuando está en la cola: sin nada cargado (o con música) se deja para la próxima. Lo que quites no vuelve.
 */
export function sincronizarNovedades(eps: Episode[]) {
  const ids = eps.map((e) => e.id); const enNov = new Set(ids);
  const hechas = new Set(leerIds("mementos-nov-hechas"));
  const actual = state.episode;
  if (actual && !esCancion(actual)) {
    const dentro = new Set(state.queue.slice(state.index).map((e) => e.id));
    const nuevos = eps.filter((e) => !hechas.has(e.id) && !dentro.has(e.id));
    if (nuevos.length) {
      const queue = [...state.queue.filter((e) => !nuevos.some((n) => n.id === e.id)), ...nuevos];
      set({ queue, index: queue.findIndex((e) => e.id === actual.id) });
    }
    for (const e of eps) hechas.add(e.id);
  }
  guardarIds("mementos-nov-hechas", [...hechas].filter((id) => enNov.has(id)));
}

function load(queue: Episode[], index: number, podcastTitle: string, podcastImage: string | null, autoplay: boolean, desde?: number) {
  const ep = queue[index];
  cFlush();
  cId = ep.id < 0 ? ep.id : null; cMs = 0; cContada = false; cUltimo = null;
  // En una cola con varios podcasts (Novedades) cada episodio trae el suyo
  podcastTitle = ep.podcast_title ?? podcastTitle;
  podcastImage = ep.podcast_image ?? podcastImage;
  set({ episode: ep, queue, index, podcastTitle, podcastImage, chapters: [], time: ep.position_ms / 1000,
    duration: ep.duration_sec, loading: autoplay, error: null });
  audio.src = ep.audio_url;
  if (ep.id > 0) { try { localStorage.removeItem(CLAVE_MUSICA); } catch { /* sin almacenamiento */ } } else guardarMusica(true);
  const start = desde ?? puntoSeg(ep);
  audio.addEventListener("loadedmetadata", () => {
    if (start > 0 && (!audio.duration || start < audio.duration - 5)) audio.currentTime = start;
  }, { once: true });
  audio.playbackRate = state.rate;
  movido = false;
  if (desde === undefined && ep.id > 0) { lastSaved = Date.now(); void refrescarPosicion(); }
  if (autoplay) audio.play().catch((e) => set({ error: `No se puede reproducir: ${e.message}`, loading: false }));
  if (ep.has_chapters) {
    api.capitulos(ep.id).then((c) => state.episode?.id === ep.id && set({ chapters: c }), () => {});
  }
  updateMediaSession();
}

/** «Reproducir a continuación»: el episodio suena justo después del actual, por delante del resto de la cola. */
export function playNext(ep: Episode, podcastTitle?: string, podcastImage?: string | null) {
  const e = { ...ep, podcast_title: ep.podcast_title ?? podcastTitle, podcast_image: ep.podcast_image ?? podcastImage };
  if (!state.episode) return void load([e], 0, e.podcast_title ?? "", e.podcast_image ?? null, true);
  if (state.episode.id === ep.id) return;
  if (state.episode.id < 0 && ep.id > 0) return void aColaDePodcasts(e, true);
  const rest = state.queue.filter((x, i) => i <= state.index || x.id !== ep.id);
  const index = rest.findIndex((x) => x.id === state.episode!.id);
  rest.splice(index + 1, 0, e);
  set({ queue: rest, index });
}
/** Lo añade al final de la cola. */
export function addToQueue(ep: Episode, podcastTitle?: string, podcastImage?: string | null) {
  const e = { ...ep, podcast_title: ep.podcast_title ?? podcastTitle, podcast_image: ep.podcast_image ?? podcastImage };
  if (!state.episode) return void load([e], 0, e.podcast_title ?? "", e.podcast_image ?? null, true);
  if (state.episode.id < 0 && ep.id > 0) return void aColaDePodcasts(e, false);
  if (state.queue.some((x) => x.id === ep.id)) return;
  set({ queue: [...state.queue, e] });
}
/** Quita de la cola lo que viene después del que suena (posición `i` dentro de «a continuación»). */
export function removeFromQueue(i: number) {
  const k = state.index + 1 + i;
  if (k <= state.index || k >= state.queue.length) return;
  set({ queue: state.queue.filter((_, j) => j !== k) });
}
export function moveInQueue(i: number, dir: -1 | 1) {
  const a = state.index + 1 + i, b = a + dir;
  if (a <= state.index || b <= state.index || b >= state.queue.length) return;
  const q = [...state.queue];
  [q[a], q[b]] = [q[b], q[a]];
  set({ queue: q });
}
/** Mueve dentro de «a continuación» de la posición `desde` a `hasta` (arrastrando con el asa). */
export function moveQueueTo(desde: number, hasta: number) {
  const a = state.index + 1 + desde, b = state.index + 1 + hasta;
  if (a <= state.index || b <= state.index || a >= state.queue.length || b >= state.queue.length || a === b) return;
  const q = [...state.queue];
  const [x] = q.splice(a, 1);
  q.splice(b, 0, x);
  set({ queue: q });
}
export function clearQueue() {
  set({ queue: state.queue.slice(0, state.index + 1) });
}
/** Salta ahora a un punto de la cola (posición dentro de «a continuación»): lo que sonaba pasa al final. */
export function playQueueAt(i: number) {
  const k = state.index + 1 + i;
  if (k <= state.index || k >= state.queue.length) return;
  save(true);
  const cur = state.episode;
  if (!cur || cur.id === state.queue[k].id) return void load(state.queue, k, state.podcastTitle, state.podcastImage, true);
  const n = saltarA(state.queue, state.index, k, { ...cur, position_ms: Math.round(audio.currentTime * 1000) });
  const ep = n.cola[n.index];
  load(n.cola, n.index, ep.podcast_title ?? state.podcastTitle, ep.podcast_image ?? state.podcastImage, true);
}

/** La X de «Suena ahora»: guarda el punto y lo quita. Si hay más, queda cargado el siguiente en pausa; si no, nada. */
export function removeCurrent() {
  if (!state.episode) return;
  const eraPodcast = state.episode.id > 0;
  elegirSiguiente();
  const n = sinActual(state.queue, state.index);
  if (!n) {
    stop();
    if (eraPodcast) marcarCola("", Date.now()); else vaciarMusica(Date.now());
    sincronizarCola();
    return;
  }
  save(true);
  audio.pause();
  load(n.cola, n.index, state.podcastTitle, state.podcastImage, false);
}

// ── La cola de podcasts se comparte con el móvil: gana el último cambio ──
const COLA_AT = "mementos-cola-at", COLA_FIRMA = "mementos-cola-firma";
const leer = (k: string) => { try { return localStorage.getItem(k); } catch { return null; } };
function marcarCola(firma: string, at: number) { try { localStorage.setItem(COLA_FIRMA, firma); localStorage.setItem(COLA_AT, String(at)); } catch { /* sin almacenamiento */ } }
const colaAt = () => Number(leer(COLA_AT)) || 0;
/** Lo que se ve de la cola: lo cargado y lo de detrás. `null` si ahora mismo no hay un podcast cargado. */
const visibles = () => (state.episode && state.episode.id > 0 ? state.queue.slice(state.index).map((e) => e.id) : null);

let colaEspera: ReturnType<typeof setTimeout> | null = null;
let trayendo = false, aplicando = false;
export function sincronizarCola(dentroDe = 800) {
  if (colaEspera) clearTimeout(colaEspera);
  colaEspera = setTimeout(() => void enviarCola(), dentroDe);
}
async function enviarCola() {
  if (trayendo) return void sincronizarCola();
  trayendo = true;
  try {
    const ids = visibles();
    const antes = colaAt();
    // Sin podcast cargado solo se manda algo si se vació a propósito
    const vaciada = leer(COLA_FIRMA) === "";
    const r = await api.cola({ at: ids || vaciada ? antes : 0, items: (ids ?? []).map((id) => ({ id })) });
    if (colaAt() !== antes) return void sincronizarCola();
    aplicarCola(r.at, r.episodios);
    await enviarMusica();
  } catch { /* sin conexión: se reintenta con el siguiente cambio */ } finally {
    trayendo = false;
  }
}
/** Carga (en pausa) la cola que llega, si es más reciente o si aquí no hay nada puesto. Nunca corta lo que suena. */
function aplicarCola(at: number, eps: Episode[]) {
  if (!audio.paused) return;
  const vacio = !state.episode;
  const esMusica = !!state.episode && state.episode.id < 0;
  if (esMusica && at <= musicaAt()) return;
  if (!vacio && !esMusica && at <= colaAt()) return;
  if (vacio && at < colaAt()) return;
  if (!eps.length) {
    if (!vacio && !esMusica) stop();
    marcarCola("", at);
    return;
  }
  const primero = eps[0];
  aplicando = true;
  try {
    marcarCola(eps.map((e) => e.id).join(","), at);
    if (state.episode?.id === primero.id) set({ queue: [...state.queue.slice(0, state.index), state.episode, ...eps.slice(1)] });
    else load(eps, 0, primero.podcast_title ?? "", primero.podcast_image ?? null, false);
  } finally {
    aplicando = false;
  }
}
listeners.add(() => {
  if (aplicando) return;
  const ids = visibles();
  if (!ids) return;
  const firma = ids.join(",");
  const antes = leer(COLA_FIRMA);
  if (firma === antes) return;
  marcarCola(firma, antes === null ? 1 : Date.now());
  sincronizarCola();
});
/** La cola de música viaja con las fichas de sus canciones; un servidor sin actualizar no la admite. */
async function enviarMusica() {
  try {
    const g = musicaGuardadaAqui();
    const antes = g?.at ?? 0;
    const r = await api.colaMusica({ at: antes, canciones: g?.cola ?? [], idx: g?.indice ?? 0, pos: Math.round((g?.t ?? 0) * 1000) });
    if (musicaAt() !== antes) return void sincronizarCola();
    if (r.at > antes) aplicarColaMusica(r);
  } catch { /* sin conexión */ }
}
function aplicarColaMusica({ at, canciones, idx, pos }: ColaMusica) {
  if (!audio.paused) return;
  const esPodcast = !!state.episode && state.episode.id > 0;
  if (esPodcast && at <= colaAt()) return;
  if (!canciones.length) {
    if (state.episode && !esPodcast) stop();
    vaciarMusica(at);
    return;
  }
  const i = Math.max(0, Math.min(idx, canciones.length - 1));
  const t = Math.max(0, pos / 1000);
  try { localStorage.setItem(CLAVE_MUSICA, JSON.stringify({ at, cola: canciones, indice: i, t, shuffle: false })); } catch { /* sin almacenamiento */ }
  const eps = canciones.map(cancionAEpisodio);
  aplicando = true;
  try {
    set({ shuffle: false });
    load(eps, i, "", null, false, t);
    set({ time: t });
  } finally {
    aplicando = false;
  }
}
// Al cambiar la cola de música (otra lista u otra canción) se apunta la hora y se comparte
let firmaMusica: string | null = null;
listeners.add(() => {
  if (!state.episode || state.episode.id > 0) return;
  const firma = state.queue.map((e) => e.id).join(",") + "|" + state.index;
  if (firma === firmaMusica) return;
  const primera = firmaMusica === null;
  firmaMusica = firma;
  if (aplicando || primera && musicaAt()) return;
  guardarMusica(true, primera ? 1 : Date.now());
  sincronizarCola();
});
/** Al abrir la web, al volver a ella y cada medio minuto en reposo: lo que se haya cambiado en el móvil. */
export function vigilarCola() {
  const mirar = () => { if (!document.hidden) sincronizarCola(100); };
  mirar();
  document.addEventListener("visibilitychange", mirar);
  window.addEventListener("focus", mirar);
  const cada = setInterval(() => { if (audio.paused) mirar(); }, 30_000);
  return () => { clearInterval(cada); document.removeEventListener("visibilitychange", mirar); window.removeEventListener("focus", mirar); };
}

// ── Música: una canción se trata como un «episodio» con número negativo (no se guarda posición ni corazón) ──
const idsCancion = new Map<string, number>();
const metaCancion = new Map<number, Cancion>();
/** La canción (de Subsonic) que corresponde a un «episodio» de música, si lo es. */
export const cancionDe = (episodeId: number): Cancion | undefined => metaCancion.get(episodeId);
// Lo escuchado de la canción que suena (para estadísticas y scrobble): cuenta como reproducción al pasar de 30 s o la mitad.
let cMs = 0, cContada = false, cUltimo: number | null = null, cId: number | null = null;
function cFlush() {
  const c = cId !== null ? metaCancion.get(cId) : undefined;
  if (!c || (cMs <= 0 && !cContada)) return;
  api.escucha({ id: c.id, title: c.titulo, artist: c.artista, album: c.album, ms: cMs, reproduccion: false }).catch(() => {});
  cMs = 0;
}
function cSeguir() {
  const c = cId !== null ? metaCancion.get(cId) : undefined;
  if (!c || audio.paused) { cUltimo = null; return; }
  const t = audio.currentTime;
  if (cUltimo !== null) { const d = (t - cUltimo) * 1000; if (d > 0 && d < 2500) cMs += d; }
  cUltimo = t;
  const dur = (isFinite(audio.duration) && audio.duration > 0 ? audio.duration : c.segundos) * 1000;
  if (!cContada && cMs >= Math.min(30_000, dur / 2)) {
    cContada = true;
    api.escucha({ id: c.id, title: c.titulo, artist: c.artista, album: c.album, ms: cMs, reproduccion: true }).catch(() => {});
    cMs = 0;
    api.sub("scrobble", { id: c.id, submission: "true" }).catch(() => {});
  }
}
export const esCancion = (e: Episode | null) => !!e && e.id < 0;
const idFalso = (cancion: string) => { let n = idsCancion.get(cancion); if (n === undefined) { n = -(idsCancion.size + 1); idsCancion.set(cancion, n); } return n; };
export const caratulaUrl = (id: string | null | undefined, size = 400) => (id ? `/api/musica/rest/getCoverArt?id=${encodeURIComponent(id)}&size=${size}` : null);
export function cancionAEpisodio(c: Cancion): Episode {
  const id = idFalso(c.id);
  metaCancion.set(id, c);
  return {
    id, podcast_id: 0, title: c.titulo, description: null, pub_date: 0,
    audio_url: `/api/musica/rest/stream?id=${encodeURIComponent(c.id)}`, image_url: caratulaUrl(c.caratula ?? c.id, 600),
    duration_sec: c.segundos, has_chapters: 0, position_ms: 0, played: 0, liked: 0, updated_at: 0, is_new: 0,
    podcast_title: [c.artista, c.album].filter(Boolean).join(" · "), podcast_image: caratulaUrl(c.caratula ?? c.id, 600),
  };
}
const mezclar = <T,>(l: T[]) => { const a = [...l]; for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; };
/** Suena `canciones` desde `i`; con `aleatorio`, en orden mezclado. */
export function playSongs(canciones: Cancion[], i = 0, aleatorio = false) {
  if (!canciones.length) return;
  set({ shuffle: aleatorio });
  if (state.episode) save(true);
  const eps = canciones.map(cancionAEpisodio);
  const q = aleatorio ? mezclar(eps) : eps;
  load(q, aleatorio ? 0 : Math.max(0, Math.min(i, q.length - 1)), "", null, true);
}
export function songsNext(canciones: Cancion[]) {
  if (aColaDeMusica(canciones, true)) return;
  const eps = canciones.map(cancionAEpisodio);
  if (!state.episode) return playSongs(canciones);
  const q = [...state.queue]; q.splice(state.index + 1, 0, ...eps); set({ queue: q });
}
export function songsLast(canciones: Cancion[]) {
  if (aColaDeMusica(canciones, false)) return;
  if (!state.episode) return playSongs(canciones);
  set({ queue: [...state.queue, ...canciones.map(cancionAEpisodio)] });
}
/** Repartidas a intervalos regulares entre lo que ya hay en la cola. */
export function songsMix(canciones: Cancion[]) {
  if (aColaDeMusica(canciones, false)) return;
  if (!state.episode) return playSongs(canciones);
  const eps = canciones.map(cancionAEpisodio);
  const rest = state.queue.slice(state.index + 1);
  const m = rest.length, k = eps.length;
  const q = [...state.queue];
  eps.forEach((e, j) => q.splice(state.index + 1 + Math.max(0, Math.min(Math.round(((j + 1) * (m + k + 1)) / (k + 1)) - 1, q.length - state.index - 1)), 0, e));
  set({ queue: q });
}
/** Suena ya, sin perder la cola: se coloca tras lo que suena y se salta a ello. */
export function songsNow(canciones: Cancion[]) {
  if (!state.episode) return playSongs(canciones);
  const q = [...state.queue]; q.splice(state.index + 1, 0, ...canciones.map(cancionAEpisodio));
  save(true);
  load(q, state.index + 1, state.podcastTitle, state.podcastImage, true);
}
/** Mezcla al azar lo que viene después de lo que suena. */
export function toggleShuffle() { set({ shuffle: !state.shuffle }); }
/** Con el modo aleatorio, deja como siguiente una de las que quedan, al azar. */
function elegirSiguiente() {
  if (!state.shuffle || state.index + 2 >= state.queue.length) return;
  const k = state.index + 1 + Math.floor(Math.random() * (state.queue.length - state.index - 1));
  const q = [...state.queue];
  [q[state.index + 1], q[k]] = [q[k], q[state.index + 1]];
  set({ queue: q });
}
export function shuffleQueue() {
  const antes = state.queue.slice(0, state.index + 1);
  set({ queue: [...antes, ...mezclar(state.queue.slice(state.index + 1))] });
}

export const toggle = () => {
  if (!audio.paused) return audio.pause();
  lastSaved = Date.now(); // que no se guarde antes de saber dónde iba
  void refrescarPosicion();
  return audio.play().catch(() => {});
};
export const seek = (sec: number) => {
  audio.currentTime = Math.max(0, Math.min(sec, audio.duration || sec));
  set({ time: audio.currentTime });
  movido = true;
  save(true);
};
export const skip = (d: number) => seek(audio.currentTime + d);
export function setRate(r: number) {
  audio.playbackRate = r;
  localStorage.setItem("velocidad", String(r));
  set({ rate: r });
}
export function next() {
  elegirSiguiente();
  if (state.index + 1 >= state.queue.length) return;
  save(true);
  const cur = state.episode;
  const acabado = audio.duration > 0 && audio.currentTime > audio.duration - 20;
  // Un podcast que se salta sin terminar pasa al final; las canciones siguen como en cualquier reproductor
  if (cur && cur.id > 0 && !acabado) {
    const n = saltarA(state.queue, state.index, state.index + 1, { ...cur, position_ms: Math.round(audio.currentTime * 1000) });
    load(n.cola, n.index, state.podcastTitle, state.podcastImage, true);
  } else load(state.queue, state.index + 1, state.podcastTitle, state.podcastImage, true);
}
export function prev() {
  if (audio.currentTime > 5 || state.index === 0) return seek(0);
  save(true);
  load(state.queue, state.index - 1, state.podcastTitle, state.podcastImage, true);
}
export function nextChapter() {
  const t = audio.currentTime * 1000;
  const c = state.chapters.find((ch) => ch.startMs > t + 500);
  if (c) seek(c.startMs / 1000);
  else next();
}
export function prevChapter() {
  const t = audio.currentTime * 1000;
  const before = state.chapters.filter((ch) => ch.startMs < t - 3000);
  seek(before.length ? before[before.length - 1].startMs / 1000 : 0);
}
/** Temporizador para dormir: baja el volumen al final, pausa y apaga el reproductor. */
let sleepTimer: ReturnType<typeof setInterval> | null = null;
export function cancelSleep() {
  if (sleepTimer) clearInterval(sleepTimer);
  sleepTimer = null;
  audio.volume = 1;
  set({ sleepLeft: null });
}
export function setSleep(minutes: number) {
  cancelSleep();
  if (!(minutes > 0)) return;
  const fin = Date.now() + minutes * 60_000;
  const paso = () => {
    const left = Math.max(0, Math.round((fin - Date.now()) / 1000));
    if (left <= 0) {
      cancelSleep();
      stop();
      return;
    }
    if (left < 15) audio.volume = left / 15;
    set({ sleepLeft: left });
  };
  sleepTimer = setInterval(paso, 1000);
  paso();
}

/** Pone o quita el corazón del episodio que suena (y de su copia en la cola). */
export function toggleLike() {
  const ep = state.episode;
  if (!ep || ep.id < 0) return;
  const si = !ep.liked;
  const poner = (e: Episode) => (e.id === ep.id ? { ...e, liked: si ? 1 : 0 } : e);
  set({ episode: poner(ep), queue: state.queue.map(poner) });
  api.corazon(ep.id, si).then(() => changeListeners.forEach((l) => l()), () => set({ episode: ep }));
}

/** Pone (o quita, con 0) la nota del episodio o la canción que suena. */
export async function ponerNota(nota: number): Promise<{ aviso?: string }> {
  const ep = state.episode;
  if (!ep) return {};
  const poner = (e: Episode) => (e.id === ep.id ? { ...e, rating: nota } : e);
  const antes = ep.rating ?? 0;
  set({ episode: poner(ep), queue: state.queue.map(poner) });
  try {
    if (ep.id < 0) {
      const c = metaCancion.get(ep.id);
      if (!c) return {};
      const r = await ponerNotaCancion(c, nota);
      return r.navidrome ? {} : { aviso: "Nota guardada en Mementos; no se pudo avisar al servidor de música" };
    }
    await api.notaEpisodio(ep.id, nota);
    changeListeners.forEach((l) => l());
    return {};
  } catch (e) {
    const volver = (x: Episode) => (x.id === ep.id ? { ...x, rating: antes } : x);
    set({ episode: volver(state.episode ?? ep), queue: state.queue.map(volver) });
    throw e;
  }
}

/** Otra pantalla ha cambiado la nota de un episodio: se refleja en lo que suena y en la cola. */
export function notaAplicada(id: number, nota: number) {
  const poner = (e: Episode) => (e.id === id ? { ...e, rating: nota } : e);
  if (state.episode?.id === id || state.queue.some((e) => e.id === id)) set({ episode: state.episode ? poner(state.episode) : null, queue: state.queue.map(poner) });
  changeListeners.forEach((l) => l());
}

export function stop() {
  save(true);
  firmaMusica = null;
  audio.pause();
  audio.removeAttribute("src");
  audio.load();
  set({ episode: null, queue: [], chapters: [], playing: false });
}

audio.addEventListener("play", () => {
  movido = true; set({ playing: true }); if (playingSince === null) playingSince = performance.now();
  // Lo que suena es lo que manda
  const ids = visibles();
  if (ids) { marcarCola(ids.join(","), Date.now()); sincronizarCola(1500); }
  else if (state.episode) { guardarMusica(true, Date.now()); sincronizarCola(1500); }
});
audio.addEventListener("playing", () => set({ loading: false, playing: true }));
audio.addEventListener("waiting", () => { if (!audio.paused) set({ loading: true }); });
audio.addEventListener("canplay", () => set({ loading: false }));
audio.addEventListener("pause", () => { tick(false); set({ playing: false, loading: false }); save(true); cFlush(); cUltimo = null; if (visibles()) sincronizarCola(1500); else if (esCancion(state.episode)) { guardarMusica(true, Date.now()); sincronizarCola(1500); } });
audio.addEventListener("seeking", () => { cUltimo = null; });
audio.addEventListener("durationchange", () => isFinite(audio.duration) && set({ duration: audio.duration }));
let lastChapter: Chapter | null = null;
audio.addEventListener("timeupdate", () => {
  set({ time: audio.currentTime });
  cSeguir();
  guardarMusica();
  if (!audio.paused) save();
  const c = currentChapter(state);
  if (c !== lastChapter) { lastChapter = c; updateMediaSession(); }
  if ("mediaSession" in navigator && isFinite(audio.duration) && audio.duration > 0) {
    try {
      navigator.mediaSession.setPositionState({ duration: audio.duration, position: Math.min(audio.currentTime, audio.duration), playbackRate: audio.playbackRate });
    } catch { /* algunos navegadores no lo admiten */ }
  }
});
audio.addEventListener("ended", () => {
  const ep = state.episode;
  if (ep) {
    tick(false);
    save(true, true, true);
    ep.played = 1;
  }
  elegirSiguiente();
  if (state.index + 1 < state.queue.length) load(state.queue, state.index + 1, state.podcastTitle, state.podcastImage, true);
  else set({ playing: false });
});
audio.addEventListener("error", () => set({ error: "No se pudo cargar el audio", loading: false, playing: false }));
window.addEventListener("pagehide", () => { save(true); cFlush(); guardarMusica(true); });

// ── Música: se recuerda lo último que sonaba (canciones de la cola, cuál y en qué punto) para seguir al volver ──
const CLAVE_MUSICA = "mementos-musica-ultima";
let musicaGuardada = 0;
/** `at` es cuándo cambió la cola (para saber si manda esta o la del móvil); sin él se conserva la que había. */
function guardarMusica(ya = false, at?: number) {
  const ep = state.episode;
  if (!ep || ep.id > 0) return;
  const ahora = Date.now();
  if (!ya && ahora - musicaGuardada < 5000) return;
  musicaGuardada = ahora;
  const cola: Cancion[] = [];
  let indice = 0;
  state.queue.forEach((e, i) => {
    const c = metaCancion.get(e.id);
    // 100 por detrás de la que suena y 500 en total
    if (c && i >= state.index - 100 && cola.length < 500) { if (i === state.index) indice = cola.length; cola.push(c); }
  });
  if (!cola.length) return;
  try { localStorage.setItem(CLAVE_MUSICA, JSON.stringify({ at: at ?? (musicaAt() || 1), cola, indice, t: Math.round(audio.readyState >= 1 ? audio.currentTime : state.time), shuffle: state.shuffle })); } catch { /* sin almacenamiento */ }
}
type MusicaLocal = { at?: number; cola?: Cancion[]; indice?: number; t?: number; shuffle?: boolean };
function musicaGuardadaAqui(): MusicaLocal | null {
  try { return JSON.parse(localStorage.getItem(CLAVE_MUSICA) ?? "null") as MusicaLocal | null; } catch { return null; }
}
/** La cola de música se ha vaciado a propósito: queda apuntado para que el móvil también la vacíe. */
function vaciarMusica(at: number) {
  firmaMusica = null;
  try { localStorage.setItem(CLAVE_MUSICA, JSON.stringify({ at, cola: [], indice: 0, t: 0 })); } catch { /* sin almacenamiento */ }
}
function musicaAt(): number {
  try { return Number((JSON.parse(localStorage.getItem(CLAVE_MUSICA) ?? "null") as { at?: number } | null)?.at) || 0; } catch { return 0; }
}
/** Al abrir la web: deja lista, sin arrancar, la última música que sonaba (si lo último fue música). */
export function restaurarMusica() {
  if (state.episode) return;
  try {
    const g = JSON.parse(localStorage.getItem(CLAVE_MUSICA) ?? "null") as { cola?: Cancion[]; indice?: number; t?: number; shuffle?: boolean } | null;
    if (!g || !Array.isArray(g.cola) || !g.cola.length) return;
    const eps = g.cola.map(cancionAEpisodio);
    const i = Math.max(0, Math.min(Number(g.indice) || 0, eps.length - 1));
    set({ shuffle: !!g.shuffle });
    const t = Math.max(0, Number(g.t) || 0);
    load(eps, i, "", null, false, t);
    set({ time: t });
  } catch { /* guardado dañado: se ignora */ }
}

function updateMediaSession() {
  if (!("mediaSession" in navigator) || !state.episode) return;
  const img = artwork(state);
  const ch = currentChapter(state);
  navigator.mediaSession.metadata = new MediaMetadata({
    title: ch?.title ? `${ch.title} · ${state.episode.title}` : state.episode.title,
    artist: state.podcastTitle,
    album: state.podcastTitle,
    artwork: img ? [{ src: img, sizes: "512x512" }] : [],
  });
}

if ("mediaSession" in navigator) {
  const ms = navigator.mediaSession;
  ms.setActionHandler("play", () => audio.play());
  ms.setActionHandler("pause", () => audio.pause());
  ms.setActionHandler("seekbackward", () => skip(-10));
  ms.setActionHandler("seekforward", () => skip(30));
  ms.setActionHandler("previoustrack", () => (state.chapters.length ? prevChapter() : prev()));
  ms.setActionHandler("nexttrack", () => (state.chapters.length ? nextChapter() : next()));
  try { ms.setActionHandler("seekto", (d) => d.seekTime !== undefined && seek(d.seekTime)); } catch { /* no disponible */ }
}

// Atajos de teclado: espacio, ←/→ (10/30 s), Mayús+←/→ (capítulo).
window.addEventListener("keydown", (e) => {
  const t = e.target as HTMLElement;
  if (!state.episode || t.closest("input, textarea, select, button, [contenteditable]") || e.ctrlKey || e.metaKey || e.altKey) return;
  if (e.key === " ") { e.preventDefault(); toggle(); }
  else if (e.key === "ArrowLeft") { e.preventDefault(); e.shiftKey ? prevChapter() : skip(-10); }
  else if (e.key === "ArrowRight") { e.preventDefault(); e.shiftKey ? nextChapter() : skip(30); }
});
