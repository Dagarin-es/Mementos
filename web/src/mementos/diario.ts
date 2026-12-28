// El diario de Mementos (Agenda, Álbum y el mes): qué se hizo cada día. Funciones puras, con pruebas en server/src/mementos.test.ts.
// Sale de los mismos datos que el Resumen (calculo.ts), así que funciona igual en la web y en la app sin servidor.
import { diaDe, type Datos, type Ficha } from "./calculo.ts";

export type Clase = "p" | "m" | "s" | "f" | "l";
export const CLASES: { id: Clase; nombre: string; uno: string }[] = [
  { id: "p", nombre: "Podcasts", uno: "podcast" }, { id: "m", nombre: "Música", uno: "música" }, { id: "s", nombre: "Series", uno: "serie" },
  { id: "f", nombre: "Películas", uno: "película" }, { id: "l", nombre: "Libros", uno: "libro" },
];
/** Adónde lleva «Abrir ficha». */
export interface Destino { tipo: "episodio" | "podcast" | "ficha"; id: number; clase: Clase }
export interface Sonada { id: string; titulo: string; artista: string; caratula: string | null; veces: number; spotify?: boolean }
export interface Entrada {
  clave: string; clase: Clase; titulo: string; detalle: string; imagen: string | null;
  /** Momento, para ordenar el día. */
  at: number; hora: string; min: number; destino?: Destino; canciones?: Sonada[];
}
export type Dias = Record<string, Entrada[]>;

export const minutos = (min: number) => {
  const m = Math.round(min);
  return m < 60 ? `${m} min` : m % 60 ? `${Math.floor(m / 60)} h ${m % 60} min` : `${Math.floor(m / 60)} h`;
};
const aMs = (dia: string) => { const [a, m, d] = dia.split("-").map(Number); return new Date(a, m - 1, d, 12).getTime(); };
/** La hora solo se enseña si es real: las fechas elegidas a mano se guardan a mediodía en punto. */
const hora = (at: number) => {
  const f = new Date(at);
  return f.getHours() === 12 && f.getMinutes() === 0 && f.getSeconds() === 0 ? "" : `${f.getHours()}:${String(f.getMinutes()).padStart(2, "0")}`;
};
const conNota = (texto: string, f: Ficha) => (f.nota ? `${texto} · ★ ${f.nota}` : texto);

/** Lo de cada día dentro de [desde, hasta). */
export function diasDe(datos: Datos, desde: number, hasta: number): Dias {
  const en = (t: number) => t >= desde && t < hasta;
  const dias: Dias = {};
  const meter = (dia: string, e: Entrada) => { (dias[dia] ??= []).push(e); };

  // Podcasts: los episodios terminados; el tiempo escuchado de cada podcast ese día se reparte entre ellos
  const pods = new Map(datos.podcasts.map((p) => [p.feed, p]));
  const tiempo = new Map<string, number>();
  for (const e of datos.escucha) if (en(aMs(e.dia))) { const k = `${e.dia}|${e.feed}`; tiempo.set(k, (tiempo.get(k) ?? 0) + e.ms / 60_000); }
  const terminados = new Map<string, Datos["terminados"]>();
  for (const t of datos.terminados) if (en(t.at)) {
    const k = `${diaDe(t.at)}|${t.feed}`;
    const l = terminados.get(k) ?? [];
    if (!l.some((x) => x.titulo === t.titulo)) l.push(t);
    terminados.set(k, l);
  }
  for (const k of new Set([...tiempo.keys(), ...terminados.keys()])) {
    const corte = k.indexOf("|"), dia = k.slice(0, corte), feed = k.slice(corte + 1);
    const p = pods.get(feed), min = tiempo.get(k) ?? 0, l = terminados.get(k) ?? [];
    if (!l.length) {
      if (min < 1) continue;
      meter(dia, { clave: `p:${k}`, clase: "p", titulo: p?.titulo ?? "Podcast", detalle: `Podcast · ${minutos(min)}`, imagen: p?.imagen ?? null, at: aMs(dia), hora: "", min,
        destino: p?.id ? { tipo: "podcast", id: p.id, clase: "p" } : undefined });
      continue;
    }
    l.forEach((t, i) => meter(dia, {
      clave: `p:${k}:${i}`, clase: "p", titulo: t.titulo, detalle: `${p?.titulo ?? "Podcast"} · escuchado${min >= 1 && i === 0 ? ` · ${minutos(min)}` : ""}`,
      imagen: t.imagen ?? p?.imagen ?? null, at: t.at, hora: hora(t.at), min: i === 0 ? min : 0,
      destino: t.epId ? { tipo: "episodio", id: t.epId, clase: "p" } : undefined,
    }));
  }

  // Música: una entrada por día, con las canciones dentro
  const musica = new Map<string, Datos["musica"]>();
  for (const m of datos.musica) if (en(m.at)) { const d = diaDe(m.at); (musica.get(d) ?? musica.set(d, []).get(d)!).push(m); }
  for (const [dia, l] of musica) {
    const min = l.reduce((a, m) => a + (m.segundos || 210), 0) / 60;
    const canciones = new Map<string, Sonada>();
    const artistas = new Map<string, number>();
    for (const m of l) {
      const deSpotify = !!m.id?.startsWith("sp:");
      const k = `${m.titulo}|${m.artista}`, v = canciones.get(k);
      if (v) { v.veces++; v.caratula ??= m.caratula; if (deSpotify) v.spotify = true; else if (!v.id || v.id.startsWith("sp:")) v.id = m.id ?? ""; } else canciones.set(k, { id: m.id ?? "", titulo: m.titulo, artista: m.artista, caratula: m.caratula, veces: 1, spotify: deSpotify });
      artistas.set(m.artista, (artistas.get(m.artista) ?? 0) + 1);
    }
    const lista = [...canciones.values()].sort((a, b) => b.veces - a.veces);
    const artista = [...artistas].sort((a, b) => b[1] - a[1])[0]?.[0] ?? "";
    const ultima = Math.max(...l.map((m) => m.at));
    meter(dia, {
      clave: `m:${dia}`, clase: "m", titulo: l.length === 1 ? l[0].titulo : `${l.length} canciones`,
      detalle: `${l.length === 1 || artistas.size === 1 ? artista : `Sobre todo ${artista}`} · ${minutos(min)}${l.every((m) => m.id?.startsWith("sp:")) ? " · de Spotify" : ""}`,
      imagen: (lista.find((c) => c.artista === artista && c.caratula) ?? lista.find((c) => c.caratula))?.caratula ?? null,
      at: ultima, hora: hora(ultima), min, canciones: lista,
    });
  }

  // Series, películas y libros. Lo apuntado con la fecha de estreno (marcado de golpe) no dice cuándo se vio
  for (const f of datos.fichas) {
    const destino = (clase: Clase): Destino | undefined => (f.id ? { tipo: "ficha", id: f.id, clase } : undefined);
    if (f.tipo === "tv") {
      const porDia = new Map<string, { k: string; at: number }[]>();
      for (const [k, at] of Object.entries(f.epsFechas)) if (en(at) && f.emision?.[k] !== diaDe(at)) { const d = diaDe(at); (porDia.get(d) ?? porDia.set(d, []).get(d)!).push({ k, at }); }
      for (const [dia, caps] of porDia) {
        caps.sort((a, b) => { const [t1, e1] = a.k.split("x").map(Number), [t2, e2] = b.k.split("x").map(Number); return t1 - t2 || e1 - e2; });
        const [t, e] = caps[0].k.split("x");
        const at = Math.max(...caps.map((c) => c.at));
        meter(dia, { clave: `s:${f.id ?? f.titulo}:${dia}`, clase: "s", titulo: f.titulo,
          detalle: caps.length === 1 ? `Capítulo T${t}·E${e}` : `${caps.length} capítulos · desde T${t}·E${e}`,
          imagen: f.poster, at, hora: hora(at), min: caps.length * (f.duracion ?? 0), destino: destino("s") });
      }
      continue;
    }
    const clase: Clase = f.tipo === "book" ? "l" : "f";
    const veces: { at: number; repe: boolean }[] = [];
    if (f.estado === "visto" && f.vistoEn > 0 && en(f.vistoEn) && !(f.tipo === "movie" && f.estreno === diaDe(f.vistoEn))) veces.push({ at: f.vistoEn, repe: false });
    for (const r of f.revistas) if (en(r)) veces.push({ at: r, repe: true });
    veces.forEach((v, i) => meter(diaDe(v.at), {
      clave: `${clase}:${f.id ?? f.titulo}:${v.at}:${i}`, clase, titulo: f.titulo,
      detalle: conNota(f.tipo === "book" ? (v.repe ? "Libro releído" : "Libro terminado") : v.repe ? "La volviste a ver" : "Película vista", f),
      imagen: f.poster, at: v.at, hora: hora(v.at), min: f.tipo === "movie" ? f.duracion ?? 0 : 0, destino: destino(clase),
    }));
  }
  for (const l of Object.values(dias)) l.sort((a, b) => b.at - a.at);
  return dias;
}

/** El primer momento del que hay algo apuntado (para saber hasta dónde se puede ir hacia atrás). 0 = nada. */
export function primero(datos: Datos): number {
  let min = Infinity;
  const ver = (t: number) => { if (t > 0 && t < min) min = t; };
  for (const e of datos.escucha) ver(aMs(e.dia));
  for (const t of datos.terminados) ver(t.at);
  for (const m of datos.musica) ver(m.at);
  for (const a of datos.artistas ?? []) ver(a.primero);
  for (const f of datos.fichas) { ver(f.vistoEn); f.revistas.forEach(ver); Object.values(f.epsFechas).forEach(ver); }
  for (const d of Object.keys(datos.notas ?? {})) ver(aMs(d));
  return Number.isFinite(min) ? min : 0;
}

export interface CifrasMes {
  total: number; media: number; racha: number; dias: number; porClase: Record<Clase, { min: number; n: number }>;
  top: { titulo: string; min: number } | null;
}
/** Las cifras de un mes («AAAA-MM»). */
export function cifrasMes(dias: Dias, mes: string): CifrasMes {
  const porClase = { p: { min: 0, n: 0 }, m: { min: 0, n: 0 }, s: { min: 0, n: 0 }, f: { min: 0, n: 0 }, l: { min: 0, n: 0 } };
  const con = Object.keys(dias).filter((d) => d.startsWith(mes) && dias[d].length).sort();
  const porTitulo = new Map<string, number>();
  let total = 0, racha = 0, seguidos = 0, anterior = 0;
  for (const d of con) {
    for (const e of dias[d]) {
      porClase[e.clase].min += e.min;
      porClase[e.clase].n += e.canciones ? e.canciones.reduce((a, c) => a + c.veces, 0) : 1;
      total += e.min;
      if (e.clase !== "m") porTitulo.set(e.titulo, (porTitulo.get(e.titulo) ?? 0) + e.min);
    }
    const n = Number(d.slice(8));
    seguidos = n === anterior + 1 ? seguidos + 1 : 1;
    anterior = n;
    racha = Math.max(racha, seguidos);
  }
  const top = [...porTitulo].filter(([, m]) => m > 0).sort((a, b) => b[1] - a[1])[0];
  return { total, media: con.length ? total / con.length : 0, racha, dias: con.length, porClase, top: top ? { titulo: top[0], min: top[1] } : null };
}

/** La nota del día cabe en dos líneas: unas 70 letras y un salto de línea como mucho. */
export const NOTA_MAX = 70;
/** Lo que queda al escribir `nuevo` sobre `antes`. Una nota antigua más larga no se recorta: solo deja de crecer. */
export function limitarNota(nuevo: string, antes: string): string {
  if (nuevo.length <= antes.length) return nuevo;
  if (antes.length >= NOTA_MAX) return antes;
  let saltos = 0;
  return nuevo.replace(/\n/g, () => (++saltos > 1 ? " " : "\n")).slice(0, NOTA_MAX);
}
