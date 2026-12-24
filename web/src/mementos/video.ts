// El vídeo vertical de los Mementos: se fotografían las fichas que se están viendo, se animan en un lienzo y se codifica
// en el propio dispositivo (WebCodecs). Igual en la web y en la app.
import { registerAacEncoder } from "@mediabunny/aac-encoder";
import { AudioBufferSource, BufferTarget, CanvasSource, Mp4OutputFormat, Output, canEncodeAudio, getFirstEncodableVideoCodec } from "mediabunny";
import { domToCanvas } from "modern-screenshot";
import logoSvg from "../../public/iconos/2.svg?raw";
import { alPulso, guion, mejorInicio, ritmo, type Ritmo, type Tramo } from "./ritmo";

const ANCHO = 1080, ALTO = 1920, FPS = 30;
/** Lo que se deja libre arriba y abajo: abajo va la firma, por encima de lo que tapa Instagram. */
const ARRIBA = 90, PIE_Y = 1575, PIE_ALTO = 196;
const VACIA = "data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7";

export interface Pedido {
  hojas: HTMLElement; titulo: string; periodo: string; acento: string;
  /** El archivo de la canción elegida; sin él, el vídeo va sin sonido. */
  cancion?: ArrayBuffer;
  traer?: (url: string) => Promise<string | false>;
  /** Carátulas del periodo, para completar la entrada cuando las fichas traen pocas polaroids. */
  recuerdos: { imagen: string; nombre: string }[];
  avance: (parte: number, que: string) => void;
  cancelado: () => boolean;
}
export interface Hecho { video: Blob; aviso: string; miniatura: string }

async function fotos(hojas: HTMLElement, selector: string, ancho: number, tope: number, traer?: Pedido["traer"], maximo = 99) {
  const l: HTMLCanvasElement[] = [];
  for (const n of [...hojas.querySelectorAll<HTMLElement>(selector)].slice(0, maximo)) {
    if (!n.offsetWidth || !n.offsetHeight) continue;
    // La ficha toma la forma del hueco del vídeo, para que entre entera sin cortarse
    const hoja = n.classList.contains("m-hoja"), antes = n.style.minHeight;
    if (hoja) n.style.minHeight = `${Math.round((n.offsetWidth * tope) / ancho)}px`;
    try {
      const scale = Math.min(ancho / n.offsetWidth, tope / n.offsetHeight);
      // Medidas propias de la ficha: en el ordenador la historia la enseña ampliada y, sin esto, salía corrida a un lado
      l.push(await domToCanvas(n, {
        width: n.offsetWidth, height: n.offsetHeight, scale, fetch: { placeholderImage: VACIA }, fetchFn: traer, style: { rotate: "0deg", translate: "0px", margin: "0" },
        filter: (x) => !(x instanceof HTMLElement && x.classList.contains("m-compartir")),
      }));
    } finally {
      n.style.minHeight = antes;
    }
  }
  return l;
}

/** Una polaroid dibujada a partir de una carátula. */
async function polaroid(r: { imagen: string; nombre: string }, traer?: Pedido["traer"]): Promise<HTMLCanvasElement | null> {
  try {
    // La imagen tiene que ser «nuestra» para poder ponerla en el vídeo
    const url = r.imagen.startsWith("data:") || r.imagen.startsWith("/") || !traer ? r.imagen : await traer(r.imagen);
    if (!url) return null;
    const img = new Image();
    img.crossOrigin = "anonymous";
    img.src = url;
    await img.decode();
    const c = document.createElement("canvas");
    c.width = 470; c.height = 560;
    const g = c.getContext("2d")!;
    g.fillStyle = "#FBF8F1";
    g.fillRect(0, 0, 470, 560);
    const lado = Math.min(img.naturalWidth || 300, img.naturalHeight || 300);
    g.drawImage(img, ((img.naturalWidth || 300) - lado) / 2, ((img.naturalHeight || 300) - lado) / 2, lado, lado, 24, 24, 422, 422);
    g.fillStyle = "#1D1B16";
    g.textAlign = "center";
    g.font = "700 46px Caveat, cursive";
    g.fillText(r.nombre.length > 22 ? r.nombre.slice(0, 21) + "…" : r.nombre, 235, 512);
    return c;
  } catch {
    return null;
  }
}

/** La canción en muestras, para sonar y para sacarle el ritmo. */
async function descodificar(datos: ArrayBuffer): Promise<AudioBuffer> {
  const ctx = new AudioContext();
  try { return await ctx.decodeAudioData(datos.slice(0)); } finally { void ctx.close(); }
}
function mono(a: AudioBuffer): Float32Array {
  const m = new Float32Array(a.getChannelData(0));
  if (a.numberOfChannels > 1) { const d = a.getChannelData(1); for (let i = 0; i < m.length; i++) m[i] = (m[i] + d[i]) / 2; }
  return m;
}
/** El trozo que suena, con entrada y salida suaves. */
function recortar(a: AudioBuffer, desde: number, dura: number): AudioBuffer {
  const hz = a.sampleRate;
  const n = Math.min(Math.round(dura * hz), a.length - Math.round(desde * hz));
  const sal = new AudioBuffer({ length: Math.max(1, n), numberOfChannels: Math.min(2, a.numberOfChannels), sampleRate: hz });
  const entra = 0.15 * hz, fin = 1.5 * hz;
  for (let c = 0; c < sal.numberOfChannels; c++) {
    const d = sal.getChannelData(c);
    d.set(a.getChannelData(c).subarray(Math.round(desde * hz), Math.round(desde * hz) + d.length));
    for (let i = 0; i < d.length; i++) d[i] *= Math.min(1, i / entra, (d.length - i) / fin);
  }
  return sal;
}

const suave = (x: number) => { const t = Math.max(0, Math.min(1, x)); return t * t * (3 - 2 * t); };
const rebote = (x: number) => { const t = Math.max(0, Math.min(1, x)) - 1; return t * t * (2.6 * t + 1.6) + 1; };

interface Escena { logo: HTMLImageElement | null; fichas: HTMLCanvasElement[]; polaroids: HTMLCanvasElement[]; titulo: string; periodo: string; acento: string; tiempos: { entrada: Tramo; fichas: Tramo[]; total: number }; pulso: number }

function fondo(g: CanvasRenderingContext2D, acento: string, t: number) {
  g.fillStyle = "#0B1020";
  g.fillRect(0, 0, ANCHO, ALTO);
  for (const [x, y, r, alfa] of [[200 + 80 * Math.sin(t / 3), 260, 900, "55"], [900, 1650 + 90 * Math.cos(t / 4), 800, "33"]] as const) {
    const d = g.createRadialGradient(x, y, 0, x, y, r);
    d.addColorStop(0, acento + alfa);
    d.addColorStop(1, acento + "00");
    g.fillStyle = d;
    g.fillRect(0, 0, ANCHO, ALTO);
  }
}

function texto(g: CanvasRenderingContext2D, t: string, y: number, tam: number, fuente: string, color: string) {
  g.fillStyle = color;
  g.textAlign = "center";
  let s = tam;
  do { g.font = fuente.replace("#", `${s}px`); s -= 4; } while (g.measureText(t).width > ANCHO - 100 && s > 30);
  g.fillText(t, ANCHO / 2, y);
}

/** La entrada: el título y las polaroids cayendo sobre la mesa, una por pulso. */
function entrada(g: CanvasRenderingContext2D, e: Escena, t: number) {
  const sitios = [[300, 760, -9], [780, 720, 7], [320, 1220, 6], [760, 1250, -6], [540, 960, 3], [260, 1580, -4], [800, 1620, 8], [540, 1420, -2]];
  const n = Math.min(e.polaroids.length, sitios.length);
  const cada = Math.min(e.pulso, (e.tiempos.entrada.dura - 1) / Math.max(1, n));
  for (let i = 0; i < n; i++) {
    const p = (t - i * cada) / 0.45;
    if (p <= 0) continue;
    const img = e.polaroids[i];
    const [x, y, giro] = sitios[i];
    const esc = Math.min(470 / img.width, 560 / img.height);
    const caida = rebote(p);
    g.save();
    g.translate(x, 300 + (y - 300) * 0.8 - (1 - caida) * 500);
    g.rotate(((giro + (1 - suave(p)) * 25) * Math.PI) / 180);
    g.scale(1.6 - 0.6 * suave(p), 1.6 - 0.6 * suave(p));
    g.globalAlpha = suave(p * 2);
    g.shadowColor = "#000a"; g.shadowBlur = 40; g.shadowOffsetY = 22;
    g.drawImage(img, (-img.width * esc) / 2, (-img.height * esc) / 2, img.width * esc, img.height * esc);
    g.restore();
  }
  g.globalAlpha = suave(t / 0.6);
  g.shadowColor = "#000c"; g.shadowBlur = 24;
  texto(g, e.titulo, 230, 82, "900 # Roboto, system-ui, sans-serif", "#FFFFFF");
  texto(g, e.periodo, 350, 96, "700 # Caveat, cursive", e.acento);
  g.shadowBlur = 0; g.globalAlpha = 1;
}

/** Una ficha: entra, late con el ritmo y, si es larga, se recorre de arriba abajo. */
function ficha(g: CanvasRenderingContext2D, e: Escena, i: number, t: number, dura: number, total: number) {
  const img = e.fichas[i];
  const margen = ARRIBA;
  const hueco = PIE_Y - 30 - ARRIBA;
  const lado = i % 2 ? 1 : -1;
  const llega = suave(t / 0.5);
  const sale = i === total - 1 ? 0 : suave((t - (dura - 0.28)) / 0.28);
  const latido = 1 + 0.012 * Math.max(0, 1 - (t % e.pulso) / 0.18);
  const alto = img.height;
  let y: number;
  if (alto <= hueco) y = margen + (hueco - alto) / 2;
  else y = margen - (alto - hueco) * suave((t - 1) / (dura - 1.8));
  g.save();
  g.globalAlpha = llega * (1 - sale);
  g.translate(ANCHO / 2 + lado * (1 - llega) * 700 - lado * sale * 500, (1 - llega) * 120);
  g.rotate((lado * ((1 - llega) * 9 - sale * 6) * Math.PI) / 180);
  const zoom = (alto <= hueco ? 1 + 0.035 * (t / dura) : 1) * latido;
  const cy = alto <= hueco ? y + alto / 2 : margen + hueco / 2;
  g.translate(0, cy); g.scale(zoom, zoom); g.translate(0, -cy);
  g.shadowColor = "#0009"; g.shadowBlur = 50; g.shadowOffsetY = 26;
  g.drawImage(img, -img.width / 2, y);
  g.restore();
  g.globalAlpha = 1;
}

/** La firma: el logo de Mementos y la invitación, en una tarjeta como la de las polaroids. */
function firma(g: CanvasRenderingContext2D, e: Escena, t: number) {
  const sombra = g.createLinearGradient(0, PIE_Y - 30, 0, ALTO);
  sombra.addColorStop(0, "rgba(11,16,32,0)");
  sombra.addColorStop(0.35, "rgba(11,16,32,.96)");
  g.fillStyle = sombra;
  g.fillRect(0, PIE_Y - 30, ANCHO, ALTO - PIE_Y + 30);
  const x = 70, ancho = ANCHO - 140, sube = (1 - suave((t - 0.4) / 0.6)) * 60;
  g.save();
  g.globalAlpha = suave((t - 0.4) / 0.6);
  g.translate(0, sube);
  g.shadowColor = "#0009"; g.shadowBlur = 30; g.shadowOffsetY = 14;
  g.fillStyle = "#FBF8F1";
  g.beginPath(); g.roundRect(x, PIE_Y, ancho, PIE_ALTO, 30); g.fill();
  g.shadowColor = "transparent";
  if (e.logo) g.drawImage(e.logo, x + 30, PIE_Y + 33, 130, 130);
  g.textAlign = "left";
  const tx = x + (e.logo ? 190 : 40), cabe = ancho - (tx - x) - 30;
  const linea = (s: string, y: number, peso: number, tam: number, color: string) => {
    let n = tam;
    do { g.font = `${peso} ${n}px Roboto, system-ui, sans-serif`; n -= 2; } while (g.measureText(s).width > cabe && n > 20);
    g.fillStyle = color;
    g.fillText(s, tx, y);
  };
  linea("Muy pronto podrás crear", PIE_Y + 58, 500, 40, "#1D1B16");
  linea("tus propios mementos.", PIE_Y + 106, 500, 40, "#1D1B16");
  linea("Visita dagarin.es/mementos", PIE_Y + 163, 900, 42, "#1F5F5B");
  g.restore();
}

export function pintar(g: CanvasRenderingContext2D, e: Escena, t: number) {
  fondo(g, e.acento, t);
  const { entrada: ini, fichas, total } = e.tiempos;
  if (t < ini.dura) {
    g.save();
    g.globalAlpha = 1;
    entrada(g, e, t);
    g.restore();
  } else {
    let i = fichas.length - 1;
    while (i > 0 && t < fichas[i].desde) i--;
    ficha(g, e, i, t - fichas[i].desde, fichas[i].dura, fichas.length);
  }
  firma(g, e, t);
  const fin = suave((t - (total - 0.5)) / 0.5);
  if (fin > 0) { g.fillStyle = `rgba(11,16,32,${fin})`; g.fillRect(0, 0, ANCHO, ALTO); }
}

export async function hacerVideo(p: Pedido): Promise<Hecho> {
  if (typeof VideoEncoder === "undefined") throw new Error("Este navegador no sabe crear vídeos. Prueba desde la app del móvil o con Chrome.");
  const codec = await getFirstEncodableVideoCodec(["avc", "vp9"], { width: ANCHO, height: ALTO });
  if (!codec) throw new Error("Este dispositivo no puede codificar vídeo vertical.");
  const seguir = () => { if (p.cancelado()) throw new DOMException("cancelado", "AbortError"); };

  p.avance(0.02, "Fotografiando las fichas…");
  await document.fonts.ready;
  p.hojas.classList.add("m-captura");
  let hojas: HTMLCanvasElement[], polaroids: HTMLCanvasElement[];
  try {
    await new Promise((ok) => requestAnimationFrame(() => requestAnimationFrame(ok)));
    hojas = await fotos(p.hojas, ".m-hoja:not(.m-portada)", 1000, PIE_Y - 30 - ARRIBA, p.traer);
    polaroids = await fotos(p.hojas, ".m-pol", 470, 700, p.traer, 8);
    const usadas = new Set([...p.hojas.querySelectorAll<HTMLImageElement>(".m-pol img")].map((x) => x.getAttribute("src")));
    for (const r of p.recuerdos) {
      if (polaroids.length >= 6) break;
      if (usadas.has(r.imagen)) continue;
      usadas.add(r.imagen);
      const c = await polaroid(r, p.traer);
      if (c) polaroids.push(c);
    }
  } finally {
    p.hojas.classList.remove("m-captura");
  }
  if (!hojas.length) throw new Error("No hay fichas que poner en el vídeo.");
  seguir();

  let sonido: AudioBuffer | undefined, r: Ritmo = { periodo: 0.6, primero: 0 }, inicio = 0;
  const altos = hojas.map((h) => h.height / (PIE_Y - 30 - ARRIBA));
  if (p.cancion) {
    p.avance(0.12, "Escuchando la canción…");
    sonido = await descodificar(p.cancion).catch(() => { throw new Error("No se puede leer esa canción. Prueba con otra."); });
    const m = mono(sonido);
    r = ritmo(m, sonido.sampleRate);
    inicio = mejorInicio(m, sonido.sampleRate, guion(r.periodo, altos).total, r);
    inicio = alPulso(inicio, r, sonido.duration);
  }
  const tiempos = guion(r.periodo, altos);
  const logo = new Image();
  logo.src = `data:image/svg+xml;charset=utf-8,${encodeURIComponent(logoSvg.replace("<svg ", /<svg[^>]*\swidth=/.test(logoSvg) ? "<svg " : '<svg width="260" height="260" '))}`;
  const conLogo = await logo.decode().then(() => true, () => false);
  const escena: Escena = { logo: conLogo ? logo : null, fichas: hojas, polaroids, titulo: p.titulo, periodo: p.periodo, acento: p.acento, tiempos, pulso: r.periodo < 0.45 ? r.periodo * 2 : r.periodo };

  const lienzo = document.createElement("canvas");
  lienzo.width = ANCHO; lienzo.height = ALTO;
  const g = lienzo.getContext("2d", { alpha: false })!;
  // Instagram quiere audio AAC: donde el dispositivo no sabe hacerlo, se hace con un codificador propio
  if (sonido && !(await canEncodeAudio("aac", { numberOfChannels: Math.min(2, sonido.numberOfChannels), sampleRate: sonido.sampleRate }))) registerAacEncoder();
  const salida = new Output({ format: new Mp4OutputFormat({ fastStart: "in-memory" }), target: new BufferTarget() });
  const video = new CanvasSource(lienzo, { codec, bitrate: 6_000_000 });
  salida.addVideoTrack(video, { frameRate: FPS });
  let audio: AudioBufferSource | undefined, aac = true;
  if (sonido) {
    const trozo = recortar(sonido, inicio, tiempos.total);
    aac = await canEncodeAudio("aac", { numberOfChannels: trozo.numberOfChannels, sampleRate: trozo.sampleRate });
    audio = new AudioBufferSource({ codec: aac ? "aac" : "opus", bitrate: 160_000 });
    salida.addAudioTrack(audio);
    sonido = trozo;
  }
  await salida.start();
  try {
    const sonando = audio && sonido ? audio.add(sonido) : undefined;
    const n = Math.round(tiempos.total * FPS);
    for (let i = 0; i < n; i++) {
      pintar(g, escena, i / FPS);
      await video.add(i / FPS, 1 / FPS);
      if (i % 10 === 0) { seguir(); p.avance(0.2 + 0.78 * (i / n), "Montando el vídeo…"); await new Promise((ok) => setTimeout(ok)); }
    }
    await sonando;
    await salida.finalize();
  } catch (e) {
    await salida.cancel().catch(() => {});
    throw e;
  }
  // Miniatura de la vista previa: sin ella, Android pone un icono gris estirado
  const primera = tiempos.fichas[0];
  pintar(g, escena, primera.desde + primera.dura * 0.7);
  const miniatura = lienzo.toDataURL("image/jpeg", 0.82);
  p.avance(1, "Listo");
  const compatible = codec === "avc" && aac;
  return { video: new Blob([salida.target.buffer!], { type: "video/mp4" }), miniatura, aviso: compatible ? "" : "Este navegador no crea el formato que mejor admite Instagram. Si Instagram no lo acepta, prueba desde otro navegador." };
}
