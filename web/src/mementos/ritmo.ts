// El ritmo de una canción, para cambiar de ficha a su compás. Cuentas puras (con pruebas): sin audio del navegador.

export interface Ritmo { periodo: number; primero: number }

const PASO = 512;

/** Lo que sube la energía en cada tramo: los golpes. */
export function golpes(muestras: Float32Array): Float32Array {
  const n = Math.floor(muestras.length / PASO);
  const sal = new Float32Array(n);
  let antes = 0;
  for (let i = 0; i < n; i++) {
    let e = 0;
    for (let j = i * PASO; j < (i + 1) * PASO; j++) e += muestras[j] * muestras[j];
    const log = Math.log1p(1000 * (e / PASO));
    sal[i] = Math.max(0, log - antes);
    antes = log;
  }
  return sal;
}

/** Cada cuántos segundos hay un pulso (entre 70 y 180 por minuto) y dónde cae el primero. Sin ritmo claro: 0,6 s. */
export function ritmo(muestras: Float32Array, hz: number): Ritmo {
  const g = golpes(muestras);
  const porSeg = hz / PASO;
  const min = Math.floor((60 / 180) * porSeg), max = Math.ceil((60 / 70) * porSeg);
  if (g.length < max * 8) return { periodo: 0.6, primero: 0 };
  const media = g.reduce((a, x) => a + x, 0) / g.length;
  const c = g.map((x) => x - media);
  const parecido = (lag: number) => { let s = 0; for (let i = lag; i < c.length; i++) s += c[i] * c[i - lag]; return s / (c.length - lag); };
  let mejor = 0, valor = 0;
  for (let lag = min; lag <= max; lag++) {
    // Ante la duda, cerca de 120 por minuto: evita quedarse con la mitad o el doble
    const bpm = (60 * porSeg) / lag;
    const v = parecido(lag) * Math.exp(-0.5 * (Math.log2(bpm / 120) / 0.9) ** 2);
    if (v > valor) { valor = v; mejor = lag; }
  }
  if (!mejor) return { periodo: 0.6, primero: 0 };
  // Afinar entre dos tramos (parábola) para que no se vaya desfasando
  const a = parecido(mejor - 1), b = parecido(mejor), d = parecido(mejor + 1);
  const ajuste = a - 2 * b + d < 0 ? Math.max(-0.5, Math.min(0.5, (0.5 * (a - d)) / (a - 2 * b + d))) : 0;
  const lag = mejor + ajuste;
  let fase = 0, suma = -1;
  for (let f = 0; f < mejor; f++) {
    let s = 0;
    for (let x = f; x < g.length; x += lag) s += g[Math.round(x)] ?? 0;
    if (s > suma) { suma = s; fase = f; }
  }
  return { periodo: lag / porSeg, primero: fase / porSeg };
}

/** Dónde empezar para coger el trozo más animado de `dura` segundos (en el pulso más cercano). */
export function mejorInicio(muestras: Float32Array, hz: number, dura: number, r: Ritmo): number {
  const total = muestras.length / hz;
  if (total <= dura + 1) return 0;
  const porSeg = 4, tramo = Math.floor(hz / porSeg);
  const e: number[] = [];
  for (let i = 0; i + tramo <= muestras.length; i += tramo) {
    let s = 0;
    for (let j = i; j < i + tramo; j += 4) s += muestras[j] * muestras[j];
    e.push(Math.sqrt(s / (tramo / 4)));
  }
  const n = Math.round(dura * porSeg);
  let s = e.slice(0, n).reduce((a, x) => a + x, 0), mejor = 0, valor = s;
  for (let i = 1; i + n <= e.length; i++) {
    s += e[i + n - 1] - e[i - 1];
    if (s > valor * 1.02) { valor = s; mejor = i; }
  }
  return alPulso(mejor / porSeg, r, total - dura);
}

export function alPulso(t: number, r: Ritmo, tope: number): number {
  let x = r.primero + Math.round((t - r.primero) / r.periodo) * r.periodo;
  while (x > tope) x -= r.periodo;
  return Math.max(0, x);
}

export interface Tramo { desde: number; dura: number }
/** Cuánto está cada ficha en pantalla: un número entero de pulsos. `altos` = cuántas pantallas ocupa cada una. */
export function guion(periodo: number, altos: number[]): { entrada: Tramo; fichas: Tramo[]; cierre: Tramo; total: number } {
  // En canciones rápidas, de dos en dos pulsos: que dé tiempo a leer
  const compas = periodo < 0.45 ? periodo * 2 : periodo;
  const pulsos = (seg: number) => Math.max(4, Math.round(seg / compas / 2) * 2);
  let t = 0;
  const tramo = (seg: number): Tramo => { const x = { desde: t, dura: pulsos(seg) * compas }; t += x.dura; return x; };
  const entrada = tramo(4);
  const fichas = altos.map((a) => tramo(Math.min(9, 3.6 + Math.max(0, a - 1) * 3)));
  // La tarjeta del final, con la invitación
  const cierre = tramo(3.6);
  return { entrada, fichas, cierre, total: t };
}
