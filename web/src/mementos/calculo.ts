// Cifras de la pantalla Mementos. Funciones puras: las usan la web y la app (la app carga este mismo código en un WebView).
// Pruebas en server/src/mementos.test.ts.

export type Que = "series" | "pelis" | "podcasts" | "musica" | "libros";
export const QUES: { id: Que; nombre: string }[] = [
  { id: "series", nombre: "Series" }, { id: "pelis", nombre: "Películas" }, { id: "podcasts", nombre: "Podcasts" },
  { id: "musica", nombre: "Música" }, { id: "libros", nombre: "Libros" },
];

export interface Ficha {
  tipo: "tv" | "movie" | "book"; titulo: string; anio: number; poster: string | null; estado: string; nota: number;
  /** Para abrir la ficha desde el diario. */
  id?: number;
  vistoEn: number; epsFechas: Record<string, number>; revistas: number[]; autor: string; estreno: string; updatedAt: number;
  /** Datos de TMDB (pueden faltar). duracion = minutos de la peli o de un capítulo. */
  generos?: string[]; duracion?: number; reparto?: string[]; presupuesto?: number; recaudacion?: number; tituloOriginal?: string;
  /** Día de emisión de cada capítulo («TxE» → AAAA-MM-DD), para no contar las series marcadas enteras. */
  emision?: Record<string, string>;
  /** Solo libros: páginas, de Google Books u Open Library. */
  paginas?: number;
}
export interface Datos {
  /** `categoria` = la que declara el propio podcast en su feed (en inglés, lista de Apple). */
  podcasts: { id?: number; feed: string; titulo: string; imagen: string | null; categoria?: string }[];
  terminados: { epId?: number; feed: string; titulo: string; at: number; publicado: number; imagen: string | null }[];
  escucha: { feed: string; dia: string; ms: number }[];
  musica: { id?: string; titulo: string; artista: string; album: string; genero: string; caratula: string | null; at: number; segundos: number }[];
  /** Resumen de todo lo escuchado, por artista: las canciones de arriba pueden no llegar tan atrás. */
  artistas?: { artista: string; n: number; primero: number; ultimo: number; caratula: string | null }[];
  fichas: Ficha[];
  /** La nota escrita de cada día («AAAA-MM-DD» → texto). */
  notas?: Record<string, string>;
}

export type Arte = "planeta" | "campo" | "onda" | "disco" | "libro" | "duna" | "silo";
export interface Top { nombre: string; detalle: string; valor: number; unidad: string; imagen: string | null; arte: Arte; tono: number }
export interface Evento { at: number; titulo: string; detalle: string; imagen: string | null; arte: Arte; tono: number; que: Que }
export interface Curiosidad { titulo: string; texto: string; fuente: string; imagen: string | null; arte: Arte; tono: number }
export interface Resumen {
  periodo: Periodo;
  episodios: number; minPodcast: number; canciones: number; minMusica: number; capitulos: number; minSeries: number;
  pelis: number; minPelis: number; libros: number; librosSinFecha: number; minutos: number; dias: number;
  topCanciones: { id: string; titulo: string; artista: string; caratula: string | null; veces: number }[];
  topArtistas: Top[]; topDiscos: Top[]; topPodcasts: Top[]; topSeries: Top[]; pelisVistas: Top[]; librosLeidos: Top[];
  generos: { nombre: string; pct: number }[]; generoMusica: string;
  notaMedia: number; mejor: Top | null;
  eventos: Evento[]; curiosidades: Curiosidad[];
  diaSemana: number[]; meses: number[]; diaRecord: { at: number; min: number } | null; racha: number;
  pendientes: { libros: number; pelis: number; series: number; masViejo: Top | null }; olvidado: Top | null;
  porQue: Que[];
  /** Para las plantillas 41 a 50. */
  activos: string[];
  record: { nombre: string; detalle: string; min: number }[];
  decadas: { decada: number; n: number }[]; antiguo: Top | null;
  actor: { nombre: string; titulos: Top[]; horas: number }[];
  todosGeneros: { nombre: string; pct: number }[];
  notas: number[];
  espera: { horas: number; n: number; feed: string; horasFeed: number } | null;
  nuevos: { nombre: string; at: number; imagen: string | null; arte: Arte; tono: number }[];
  antes: { nombre: string; antes: number; ahora: number }[]; antesNombre: string; antesMin: number;
  /** Plantillas 51 y 52: páginas leídas y de qué van los podcasts. */
  paginas: { total: number; libros: number; gordo: Top | null };
  temas: { nombre: string; min: number; pct: number }[];
}

export type Tipo = "semana" | "mes" | "anio" | "medida";
export interface Periodo { tipo: Tipo; desde: number; hasta: number }

const MESES = ["enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"];
const DIAS = ["lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"];
const d0 = (a: number, m: number, d: number) => new Date(a, m, d).getTime();
export const diaDe = (ms: number) => { const f = new Date(ms); return `${f.getFullYear()}-${String(f.getMonth() + 1).padStart(2, "0")}-${String(f.getDate()).padStart(2, "0")}`; };
const aMs = (dia: string) => { const [a, m, d] = dia.split("-").map(Number); return new Date(a, m - 1, d, 12).getTime(); };
export const fechaCorta = (ms: number) => { const f = new Date(ms); return `${f.getDate()} de ${MESES[f.getMonth()]}`; };

/** Periodo [desde, hasta). `salto` = cuántos hacia atrás (0 = el actual). */
export function periodo(tipo: Exclude<Tipo, "medida">, salto: number, ahora = Date.now()): Periodo {
  const f = new Date(ahora);
  if (tipo === "semana") {
    const lunes = new Date(f.getFullYear(), f.getMonth(), f.getDate() - ((f.getDay() + 6) % 7) - 7 * salto);
    return { tipo, desde: lunes.getTime(), hasta: d0(lunes.getFullYear(), lunes.getMonth(), lunes.getDate() + 7) };
  }
  if (tipo === "mes") return { tipo, desde: d0(f.getFullYear(), f.getMonth() - salto, 1), hasta: d0(f.getFullYear(), f.getMonth() - salto + 1, 1) };
  return { tipo, desde: d0(f.getFullYear() - salto, 0, 1), hasta: d0(f.getFullYear() - salto + 1, 0, 1) };
}
/** Por defecto, el mes anterior; en diciembre, el año en curso. */
export const periodoPorDefecto = (ahora = Date.now()) => (new Date(ahora).getMonth() === 11 ? periodo("anio", 0, ahora) : periodo("mes", 1, ahora));
export function nombrePeriodo(p: Periodo): string {
  const f = new Date(p.desde);
  if (p.tipo === "anio") return String(f.getFullYear());
  if (p.tipo === "mes") return `${MESES[f.getMonth()]} de ${f.getFullYear()}`;
  const fin = p.hasta - 3600_000;
  return `del ${fechaCorta(p.desde)} al ${fechaCorta(fin)}`;
}

const tono = (s: string) => { let h = 0; for (const c of s) h = (h * 31 + c.charCodeAt(0)) % 360; return h - 180; };
const nf = (n: number) => String(Math.round(n)).replace(/\B(?=(\d{3})+(?!\d))/g, ".");
export const numero = nf;
export const horas = (min: number) => (min >= 120 ? `${nf(min / 60)} h` : `${nf(min)} min`);

function agrupa<T>(l: T[], clave: (t: T) => string) {
  const m = new Map<string, T[]>();
  for (const x of l) { const k = clave(x); if (!k) continue; const g = m.get(k); if (g) g.push(x); else m.set(k, [x]); }
  return [...m.entries()];
}
const top = (nombre: string, valor: number, unidad: string, imagen: string | null, arte: Arte, detalle = ""): Top =>
  ({ nombre, valor, unidad, imagen, arte, detalle: detalle || `${nf(valor)} ${unidad}`, tono: tono(nombre) });
const porValor = (a: Top, b: Top) => b.valor - a.valor || a.nombre.localeCompare(b.nombre);

const TEMAS: Record<string, string> = {
  Arts: "Arte", Business: "Economía y empresa", Comedy: "Humor", Education: "Educación", Fiction: "Ficción", Government: "Política",
  "Health & Fitness": "Salud", History: "Historia", "Kids & Family": "Familia", Leisure: "Ocio", Music: "Música", News: "Actualidad",
  "Religion & Spirituality": "Religión", Science: "Ciencia", "Society & Culture": "Sociedad y cultura", Sports: "Deporte",
  Technology: "Tecnología", "True Crime": "Crónica negra", "TV & Film": "Cine y series",
};
/** La categoría del feed, en castellano; si no es de la lista de Apple, tal cual. */
export const temaDe = (c: string) => TEMAS[c] ?? c;

export function calcular(datos: Datos, p: Periodo, quiero: Que[], ahora = Date.now(), comparar = true): Resumen {
  const q = (x: Que) => quiero.includes(x);
  const en = (t: number) => t >= p.desde && t < p.hasta && t <= ahora + 86_400_000;
  const min: { at: number; min: number }[] = [];
  const eventos: Evento[] = [];
  const ev = (at: number, que: Que, titulo: string, detalle: string, imagen: string | null, arte: Arte) =>
    eventos.push({ at, que, titulo, detalle, imagen, arte, tono: tono(titulo) });

  // Podcasts
  const pods = new Map(datos.podcasts.map((x) => [x.feed, x]));
  const escucha = q("podcasts") ? datos.escucha.filter((e) => en(aMs(e.dia))) : [];
  const terminados = q("podcasts") ? datos.terminados.filter((t) => en(t.at)) : [];
  const minPodcast = escucha.reduce((a, e) => a + e.ms, 0) / 60_000;
  for (const e of escucha) min.push({ at: aMs(e.dia), min: e.ms / 60_000 });
  const topPodcasts = agrupa(escucha, (e) => e.feed).map(([feed, l]) => {
    const m = l.reduce((a, e) => a + e.ms, 0) / 60_000;
    const x = pods.get(feed);
    return top(x?.titulo ?? feed, m, "min", x?.imagen ?? null, "onda", horas(m));
  }).filter((t) => t.valor >= 1).sort(porValor);
  for (const [feed, l] of agrupa(q("podcasts") ? datos.terminados : [], (t) => t.feed)) {
    const primero = l.reduce((a, b) => (b.at < a.at ? b : a));
    if (en(primero.at)) ev(primero.at, "podcasts", `Primero de «${pods.get(feed)?.titulo ?? "un podcast"}»`, primero.titulo, primero.imagen ?? pods.get(feed)?.imagen ?? null, "onda");
  }

  // Música
  const musica = q("musica") ? datos.musica.filter((m) => en(m.at)) : [];
  const minMusica = musica.reduce((a, m) => a + (m.segundos || 210), 0) / 60;
  for (const m of musica) min.push({ at: m.at, min: (m.segundos || 210) / 60 });
  const topArtistas = agrupa(musica, (m) => m.artista).map(([n, l]) => top(n, l.length, l.length === 1 ? "canción" : "canciones", l.find((x) => x.caratula)?.caratula ?? null, "disco")).sort(porValor);
  const topCanciones = agrupa(musica, (m) => m.id ?? "").map(([id, l]) => ({ id, titulo: l[0].titulo, artista: l[0].artista, caratula: l.find((x) => x.caratula)?.caratula ?? null, veces: l.length }))
    .sort((a, b) => b.veces - a.veces || a.titulo.localeCompare(b.titulo)).slice(0, 12);
  const topDiscos = agrupa(musica, (m) => m.album).map(([n, l]) => top(n, l.length, "veces", l.find((x) => x.caratula)?.caratula ?? null, "disco")).sort(porValor);
  const generoMusica = agrupa(musica, (m) => m.genero).sort((a, b) => b[1].length - a[1].length)[0]?.[0] ?? "";

  // Series, películas y libros. Lo apuntado con la fecha de estreno (serie o peli marcada de golpe) no dice cuándo se vio.
  const series = q("series") ? datos.fichas.filter((f) => f.tipo === "tv") : [];
  const caps: { f: Ficha; k: string; at: number }[] = [];
  for (const f of series) for (const [k, at] of Object.entries(f.epsFechas)) if (en(at) && f.emision?.[k] !== diaDe(at)) caps.push({ f, k, at });
  for (const c of caps) min.push({ at: c.at, min: c.f.duracion ?? 0 });
  const porSerie = agrupa(caps, (c) => c.f.titulo);
  const topSeries = porSerie.map(([n, l]) => top(n, l.length, l.length === 1 ? "capítulo" : "capítulos", l[0].f.poster, "silo")).sort(porValor);
  for (const [n, l] of porSerie) {
    const f = l[0].f;
    const primera = Math.min(...Object.values(f.epsFechas));
    if (en(primera) && l.some((c) => c.at === primera)) ev(primera, "series", `Empezaste ${n}`, fechaCorta(primera), f.poster, "silo");
    if (f.estado === "visto" && en(f.vistoEn) && l.some((c) => diaDe(c.at) === diaDe(f.vistoEn))) ev(f.vistoEn, "series", `Terminaste ${n}`, f.nota ? `Tu nota: ${f.nota}` : fechaCorta(f.vistoEn), f.poster, "silo");
  }
  const vistas = (tipo: "movie" | "book") => datos.fichas.filter((f) => f.tipo === tipo).flatMap((f) => {
    const l: { f: Ficha; at: number; repe: boolean }[] = [];
    if (f.estado === "visto" && en(f.vistoEn) && !(tipo === "movie" && f.estreno === diaDe(f.vistoEn))) l.push({ f, at: f.vistoEn, repe: false });
    for (const r of f.revistas) if (en(r)) l.push({ f, at: r, repe: true });
    return l;
  }).sort((a, b) => a.at - b.at);
  const pelis = q("pelis") ? vistas("movie") : [];
  const libros = q("libros") ? vistas("book") : [];
  for (const x of pelis) { min.push({ at: x.at, min: x.f.duracion ?? 0 }); ev(x.at, "pelis", x.f.titulo, (x.repe ? "La volviste a ver" : "Película") + (x.f.nota ? ` · ${x.f.nota} ★` : ""), x.f.poster, "planeta"); }
  for (const x of libros) ev(x.at, "libros", x.f.titulo, "Libro terminado" + (x.f.nota ? ` · ${x.f.nota} ★` : ""), x.f.poster, "libro");
  const deFicha = (f: Ficha, arte: Arte): Top => top(f.titulo, f.nota, "★", f.poster, arte, f.nota ? `tu nota: ${f.nota}` : f.autor || String(f.anio || ""));
  const pelisVistas = pelis.map((x) => deFicha(x.f, "planeta")).sort(porValor);
  const librosLeidos = libros.map((x) => deFicha(x.f, "libro"));
  const librosSinFecha = q("libros") ? datos.fichas.filter((f) => f.tipo === "book" && f.estado === "visto" && !f.vistoEn).length : 0;

  const tocadas = [...porSerie.map(([, l]) => l[0].f), ...pelis.map((x) => x.f)];
  const cuentaGen = agrupa(tocadas.flatMap((f) => f.generos ?? []), (g) => g).map(([n, l]) => ({ n, c: l.length })).sort((a, b) => b.c - a.c);
  const totalGen = cuentaGen.reduce((a, g) => a + g.c, 0);
  const generos = cuentaGen.slice(0, 3).map((g) => ({ nombre: g.n, pct: Math.round((g.c * 100) / totalGen) }));
  const conNota = [...tocadas, ...libros.map((x) => x.f)].filter((f) => f.nota > 0);
  const notaMedia = conNota.length ? conNota.reduce((a, f) => a + f.nota, 0) / conNota.length : 0;
  const m = [...conNota].sort((a, b) => b.nota - a.nota)[0];
  const mejor = m ? deFicha(m, m.tipo === "book" ? "libro" : m.tipo === "tv" ? "silo" : "planeta") : null;

  // Ritmo
  const porDia = new Map<string, number>();
  const activos = new Set<string>();
  for (const x of min) porDia.set(diaDe(x.at), (porDia.get(diaDe(x.at)) ?? 0) + x.min);
  for (const k of porDia.keys()) activos.add(k);
  for (const e of eventos) activos.add(diaDe(e.at));
  for (const c of caps) activos.add(diaDe(c.at));
  const diaSemana = [0, 0, 0, 0, 0, 0, 0];
  const meses = Array<number>(12).fill(0);
  for (const x of min) { const f = new Date(x.at); diaSemana[(f.getDay() + 6) % 7] += x.min; meses[f.getMonth()] += x.min; }
  const rec = [...porDia.entries()].sort((a, b) => b[1] - a[1])[0];
  const diaRecord = rec && rec[1] >= 30 ? { at: aMs(rec[0]), min: rec[1] } : null;
  if (diaRecord) ev(diaRecord.at, "podcasts", "Tu día récord", `${horas(diaRecord.min)} en un día`, null, "onda");
  let racha = 0, seguidos = 0, anterior = "";
  for (const k of [...activos].sort()) {
    seguidos = anterior && diaDe(aMs(anterior) + 86_400_000) === k ? seguidos + 1 : 1;
    racha = Math.max(racha, seguidos); anterior = k;
  }

  // Curiosidades: solo lo que se puede calcular o viene en los datos. Nada inventado.
  const curiosidades: Curiosidad[] = [];
  const cur = (titulo: string, texto: string, fuente: string, imagen: string | null = null, arte: Arte = "duna") =>
    curiosidades.push({ titulo, texto, fuente, imagen, arte, tono: tono(titulo) });
  const HIST = "Calculado con tu historial";
  if (diaRecord) cur("Tu récord", `El ${fechaCorta(diaRecord.at)} sumaste ${horas(diaRecord.min)} entre lo que viste y escuchaste.`, HIST, null, "onda");
  const maxDia = Math.max(...diaSemana);
  if (maxDia >= 60) cur("Tu día favorito", `El ${DIAS[diaSemana.indexOf(maxDia)]} es cuando más le das: ${horas(maxDia)} en total.`, HIST);
  if (racha >= 3) cur("Sin fallar", `Estuviste ${racha} días seguidos viendo, leyendo o escuchando algo.`, HIST);
  const mismoDia = terminados.filter((t) => t.publicado && t.at - t.publicado < 86_400_000 && t.at >= t.publicado).length;
  if (terminados.length >= 5 && mismoDia >= 2) cur("Recién salidos", `${mismoDia} de ${terminados.length} episodios los terminaste antes de que cumplieran un día.`, HIST, null, "onda");
  const actores = agrupa(tocadas.flatMap((f) => (f.reparto ?? []).map((a) => ({ a, t: f.titulo, f }))), (x) => x.a).filter(([, l]) => l.length > 1).sort((a, b) => b[1].length - a[1].length)[0];
  if (actores) cur(actores[0], `Sale en ${actores[1].length} cosas que has visto: ${actores[1].map((x) => x.t).slice(0, 4).join(", ")}.`, "Reparto: TMDB", actores[1][0].f.poster, "planeta");
  for (const x of pelis.slice(-12)) {
    const f = x.f;
    const edad = new Date(x.at).getFullYear() - f.anio;
    if (f.presupuesto && f.recaudacion && f.presupuesto > 1_000_000 && f.recaudacion > 1_000_000) {
      const veces = f.recaudacion / f.presupuesto;
      cur(f.titulo, `Costó ${nf(f.presupuesto / 1e6)} millones de dólares y recaudó ${nf(f.recaudacion / 1e6)}${veces >= 2 ? `: ${veces.toFixed(1).replace(".", ",")} veces más` : veces < 1 ? ". No cubrió ni el presupuesto" : ""}.`, "Cifras: TMDB", f.poster, "planeta");
    } else if (f.anio > 1900 && edad >= 15) cur(f.titulo, `La viste ${edad} años después de su estreno.`, "Fecha de estreno: TMDB", f.poster, "planeta");
  }
  for (const x of libros) if (x.f.anio > 1000 && new Date(x.at).getFullYear() - x.f.anio >= 20) cur(x.f.titulo, `Se publicó en ${x.f.anio}, ${new Date(x.at).getFullYear() - x.f.anio} años antes de que lo terminaras.`, "Datos del libro", x.f.poster, "libro");
  const haceUnAnio = datos.fichas.find((f) => f.estado === "visto" && f.vistoEn && Math.abs(f.vistoEn - (ahora - 365 * 86_400_000)) < 3 * 86_400_000 && f.estreno !== diaDe(f.vistoEn));
  if (haceUnAnio) cur("Hace un año", `Por estas fechas terminaste «${haceUnAnio.titulo}».`, HIST, haceUnAnio.poster);

  // Pendientes y olvidados (no dependen del periodo)
  const pend = datos.fichas.filter((f) => (f.tipo === "book" ? q("libros") : f.tipo === "movie" ? q("pelis") : q("series")) && f.estado === "pendiente");
  const viejo = [...pend].filter((f) => f.updatedAt > 0).sort((a, b) => a.updatedAt - b.updatedAt)[0];
  const pendientes = {
    libros: pend.filter((f) => f.tipo === "book").length, pelis: pend.filter((f) => f.tipo === "movie").length, series: pend.filter((f) => f.tipo === "tv").length,
    masViejo: viejo ? top(viejo.titulo, Math.floor((ahora - viejo.updatedAt) / 86_400_000), "días", viejo.poster, viejo.tipo === "book" ? "libro" : "planeta", `esperando desde el ${fechaCorta(viejo.updatedAt)}`) : null,
  };
  const historia = !q("musica") ? [] : datos.artistas ?? agrupa(datos.musica, (x) => x.artista).map(([artista, l]) => ({
    artista, n: l.length, primero: Math.min(...l.map((x) => x.at)), ultimo: Math.max(...l.map((x) => x.at)), caratula: l.find((x) => x.caratula)?.caratula ?? null }));
  const olvidados = historia.filter((a) => a.artista && a.n >= 5 && a.ultimo < ahora - 60 * 86_400_000).sort((a, b) => b.n - a.n)[0];
  const olvidado = olvidados ? top(olvidados.artista, olvidados.n, olvidados.n === 1 ? "canción" : "canciones", olvidados.caratula, "disco", `no suena desde el ${fechaCorta(olvidados.ultimo)}`) : null;

  // Páginas: solo de los libros en los que se sabe cuántas tienen
  const conPag = libros.filter((x) => (x.f.paginas ?? 0) > 0);
  const gordoF = [...conPag].sort((a, b) => b.f.paginas! - a.f.paginas!)[0]?.f;
  const paginas = {
    total: conPag.reduce((a, x) => a + x.f.paginas!, 0), libros: conPag.length,
    gordo: gordoF ? top(gordoF.titulo, gordoF.paginas!, "páginas", gordoF.poster, "libro") : null,
  };
  // De qué van los podcasts que has escuchado, por minutos
  const porTema = agrupa(escucha, (e) => temaDe(pods.get(e.feed)?.categoria ?? ""))
    .map(([nombre, l]) => ({ nombre, min: l.reduce((a, e) => a + e.ms, 0) / 60_000 })).filter((t) => t.min >= 1).sort((a, b) => b.min - a.min);
  const minTemas = porTema.reduce((a, t) => a + t.min, 0);
  const temas = porTema.slice(0, 5).map((t) => ({ ...t, pct: Math.round((t.min * 100) / minTemas) }));

  const minSeries = caps.reduce((a, c) => a + (c.f.duracion ?? 0), 0);
  const minPelis = pelis.reduce((a, x) => a + (x.f.duracion ?? 0), 0);
  const porQue: Que[] = [];
  if (caps.length) porQue.push("series");
  if (pelis.length) porQue.push("pelis");
  if (escucha.length || terminados.length) porQue.push("podcasts");
  if (musica.length) porQue.push("musica");
  if (libros.length) porQue.push("libros");
  eventos.sort((a, b) => a.at - b.at);

  // El día récord, por partes
  const record: Resumen["record"] = [];
  if (diaRecord) {
    const d = diaDe(diaRecord.at), delDia = (t: number) => diaDe(t) === d;
    const c = caps.filter((x) => delDia(x.at)), pe = pelis.filter((x) => delDia(x.at)), mu = musica.filter((x) => delDia(x.at));
    const po = escucha.filter((x) => x.dia === d).reduce((a, x) => a + x.ms, 0) / 60_000;
    if (c.length) record.push({ nombre: "Series", detalle: `${c.length} ${c.length === 1 ? "capítulo" : "capítulos"}`, min: c.reduce((a, x) => a + (x.f.duracion ?? 0), 0) });
    if (pe.length) record.push({ nombre: "Cine", detalle: pe.length === 1 ? pe[0].f.titulo : `${pe.length} películas`, min: pe.reduce((a, x) => a + (x.f.duracion ?? 0), 0) });
    if (mu.length) record.push({ nombre: "Música", detalle: `${mu.length} ${mu.length === 1 ? "canción" : "canciones"}`, min: mu.reduce((a, x) => a + (x.segundos || 210), 0) / 60 });
    if (po >= 1) record.push({ nombre: "Podcasts", detalle: horas(po), min: po });
  }
  // De cuándo es lo que se ha visto y leído
  const conAnio = [...tocadas, ...libros.map((x) => x.f)].filter((f) => f.anio > 1000);
  const decadas = agrupa(conAnio, (f) => String(Math.floor(f.anio / 10) * 10)).map(([d, l]) => ({ decada: Number(d), n: l.length })).sort((a, b) => a.decada - b.decada);
  const viejaF = [...conAnio].sort((a, b) => a.anio - b.anio)[0];
  const antiguo = viejaF ? { ...deFicha(viejaF, viejaF.tipo === "book" ? "libro" : "planeta"), valor: viejaF.anio } : null;
  // Caras que se repiten
  const minDe = (f: Ficha) => (f.tipo === "tv" ? caps.filter((c) => c.f === f).length : pelis.filter((x) => x.f === f).length) * (f.duracion ?? 0);
  const actor = agrupa(tocadas.flatMap((f) => (f.reparto ?? []).map((a) => ({ a, f }))), (x) => x.a)
    .filter(([, l]) => l.length > 1).sort((a, b) => b[1].length - a[1].length).slice(0, 3)
    .map(([nombre, l]) => ({ nombre, titulos: l.map((x) => deFicha(x.f, x.f.tipo === "tv" ? "silo" : "planeta")), horas: l.reduce((a, x) => a + minDe(x.f), 0) / 60 }));
  const todosGeneros = cuentaGen.slice(0, 5).map((g) => ({ nombre: g.n, pct: Math.round((g.c * 100) / totalGen) }));
  const notas = Array<number>(11).fill(0);
  for (const f of conNota) notas[Math.max(0, Math.min(10, Math.round(f.nota)))]++;
  // Cuánto se tarda en terminar un episodio desde que sale (los de hace más de un mes son de archivo)
  const esperas = terminados.filter((t) => t.publicado && t.at >= t.publicado && t.at - t.publicado < 30 * 86_400_000).map((t) => ({ feed: t.feed, h: (t.at - t.publicado) / 3_600_000 }));
  const media = (l: { h: number }[]) => l.reduce((a, x) => a + x.h, 0) / l.length;
  const rapido = agrupa(esperas, (x) => x.feed).filter(([, l]) => l.length >= 2).sort((a, b) => media(a[1]) - media(b[1]))[0];
  const espera = esperas.length >= 3 ? { horas: media(esperas), n: esperas.length, feed: rapido ? pods.get(rapido[0])?.titulo ?? "" : "", horasFeed: rapido ? media(rapido[1]) : 0 } : null;
  // Lo que no había sonado ni se había visto antes de este periodo. Solo si hay historial anterior.
  const nuevos: Resumen["nuevos"] = [];
  const estrenar = <T,>(todo: T[], clave: (x: T) => string, at: (x: T) => number, imagen: (x: T) => string | null, arte: Arte) => {
    if (!todo.some((x) => at(x) < p.desde)) return;
    for (const [n, l] of agrupa(todo, clave)) {
      const primero = Math.min(...l.map(at));
      if (en(primero)) nuevos.push({ nombre: n, at: primero, imagen: l.map(imagen).find(Boolean) ?? null, arte, tono: tono(n) });
    }
  };
  estrenar(historia, (a) => a.artista, (a) => a.primero, (a) => datos.musica.find((m) => m.artista === a.artista && m.caratula)?.caratula ?? a.caratula, "disco");
  estrenar(q("podcasts") ? datos.terminados : [], (t) => pods.get(t.feed)?.titulo ?? "", (t) => t.at, (t) => pods.get(t.feed)?.imagen ?? t.imagen, "onda");
  estrenar(series.flatMap((f) => Object.entries(f.epsFechas).filter(([k, at]) => f.emision?.[k] !== diaDe(at)).map(([, at]) => ({ f, at }))), (x) => x.f.titulo, (x) => x.at, (x) => x.f.poster, "silo");
  // Frente al periodo anterior de la misma duración
  let antes: Resumen["antes"] = [], antesNombre = "", antesMin = 0;
  if (comparar) {
    const pa = anterior_(p);
    const a = calcular(datos, pa, quiero, ahora, false);
    antes = ([["capítulos", a.capitulos, caps.length], ["películas", a.pelis, pelis.length], ["canciones", a.canciones, musica.length], ["episodios", a.episodios, terminados.length], ["libros", a.libros, libros.length]] as const)
      .filter(([, x, y]) => x > 0 && y > 0).map(([nombre, x, y]) => ({ nombre, antes: x, ahora: y }));
    antesNombre = nombrePeriodo(pa); antesMin = a.minutos;
  }
  return {
    activos: [...activos].sort(), record, decadas, antiguo, actor, todosGeneros, notas, espera,
    paginas, temas,
    nuevos: nuevos.filter((x) => x.nombre).sort((a, b) => a.at - b.at), antes, antesNombre, antesMin,
    periodo: p, episodios: terminados.length, minPodcast, canciones: musica.length, minMusica, capitulos: caps.length, minSeries,
    pelis: pelis.length, minPelis, libros: libros.length, librosSinFecha, minutos: minPodcast + minMusica + minSeries + minPelis, dias: activos.size,
    topCanciones, topArtistas, topDiscos, topPodcasts, topSeries, pelisVistas, librosLeidos, generos, generoMusica, notaMedia, mejor,
    eventos, curiosidades, diaSemana, meses, diaRecord, racha, pendientes, olvidado, porQue,
  };
}

/** El periodo anterior: el año, mes o semana de antes; a medida, los mismos días justo antes. */
export function anterior_(p: Periodo): Periodo {
  const f = new Date(p.desde);
  if (p.tipo === "anio") return { tipo: p.tipo, desde: new Date(f.getFullYear() - 1, 0, 1).getTime(), hasta: p.desde };
  if (p.tipo === "mes") return { tipo: p.tipo, desde: new Date(f.getFullYear(), f.getMonth() - 1, 1).getTime(), hasta: p.desde };
  return { tipo: p.tipo, desde: p.desde - (p.hasta - p.desde), hasta: p.desde };
}

/** «212 episodios», «1 libro»… solo lo que tiene algo. */
export function cifras(r: Resumen): { n: string; texto: string; que: Que; detalle: string }[] {
  const l: { n: string; texto: string; que: Que; detalle: string }[] = [];
  const add = (v: number, uno: string, varios: string, que: Que, detalle: string) => { if (v > 0) l.push({ n: nf(v), texto: v === 1 ? uno : varios, que, detalle }); };
  add(r.episodios || (r.minPodcast >= 1 ? 1 : 0), "episodio de podcast", "episodios de podcast", "podcasts", r.minPodcast >= 1 ? horas(r.minPodcast) : "");
  add(r.canciones, "canción", "canciones", "musica", horas(r.minMusica));
  add(r.capitulos, "capítulo", "capítulos", "series", r.minSeries ? horas(r.minSeries) : "");
  add(r.pelis, "película", "películas", "pelis", r.minPelis ? horas(r.minPelis) : "");
  add(r.libros, "libro", "libros", "libros", "");
  return l;
}

// ---------- Qué pantallas se encadenan ----------
export const BLOQUES = {
  portada: ["mesa", "revista", "fotomaton", "cartel", "postal", "corcho", "marquesina"],
  cifras: ["cifras", "mosaico", "estanteria", "podio", "marcador", "anillos", "etiqueta", "carrera", "equivale", "cromos", "racha", "record", "generos", "critico", "comparar", "espera", "paginas"],
  fechas: ["cuerda", "entradas", "cielo", "metro", "calendario", "cuaderno", "negativos", "chat", "extremos", "decadas"],
  curiosidad: ["vuelta", "periodico", "adivina", "fichero", "enciclopedia", "postits", "titular", "duelo", "caras", "nuevas", "mentira", "temas"],
  cierre: ["cajon", "ticket", "casete", "carta", "diploma", "pasaporte"],
} as const;
export type Plantilla = (typeof BLOQUES)[keyof typeof BLOQUES][number];

export function sirve(t: Plantilla, r: Resumen): boolean {
  const tops = [r.topArtistas, r.topPodcasts, r.topSeries];
  switch (t) {
    case "mosaico": return r.periodo.tipo === "anio" && r.meses.filter((m) => m > 0).length >= 3;
    case "estanteria": return r.librosLeidos.length + r.topDiscos.length + r.topSeries.length >= 4;
    case "podio": return tops.some((l) => l.length >= 2);
    case "cuerda": case "entradas": case "cielo": case "metro": return r.eventos.length >= 3;
    case "vuelta": case "periodico": case "fichero": return r.curiosidades.length >= 2;
    case "adivina": return tops.some((l) => l.length >= 3 && l[0].valor > l[1].valor);
    default: return true;
  }
}

/** Cuántas pantallas de cada bloque. Periodos cortos: portada, cifras y cierre. */
export function encadenar(r: Resumen, anteriores: string[], azar: () => number = Math.random, mas: Partial<Record<string, (r: Resumen) => boolean>> = {}): Plantilla[] {
  const corto = r.periodo.hasta - r.periodo.desde <= 10 * 86_400_000;
  const bloques = corto ? ([["portada", 1], ["cifras", 2], ["cierre", 1]] as const) : ([["portada", 1], ["cifras", 3], ["fechas", 2], ["curiosidad", 2], ["cierre", 1]] as const);
  const sale: Plantilla[] = [];
  for (const [b, cuantas] of bloques) {
    const validas = (BLOQUES[b] as readonly Plantilla[]).filter((t) => (mas[t] ? mas[t]!(r) : sirve(t, r)));
    const nuevas = validas.filter((t) => !anteriores.includes(t));
    const viejas = validas.filter((t) => anteriores.includes(t));
    for (let i = 0; i < cuantas; i++) {
      const de = nuevas.length ? nuevas : viejas;
      if (de.length) sale.push(de.splice(Math.min(de.length - 1, Math.floor(azar() * de.length)), 1)[0]);
    }
  }
  return sale;
}
