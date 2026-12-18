// Ordenar Novedades y Podcasts, y el orden que deja el usuario al arrastrar (se guarda en este navegador).
import { useCallback, useEffect, useLayoutEffect, useRef, useState } from "react";
import type { Episode, Podcast } from "./api";

export type Orden = "nuevo" | "antiguo" | "az" | "za" | "largo" | "corto" | "manual";
export const ETIQUETAS: Record<Orden, string> = {
  nuevo: "Más nuevo primero", antiguo: "Más antiguo primero", az: "Alfabético (A → Z)", za: "Alfabético inverso (Z → A)",
  largo: "Más largo primero", corto: "Más corto primero", manual: "Mi orden (arrastrando)",
};
export const ORDENES_NOVEDADES: Orden[] = ["nuevo", "antiguo", "az", "za", "largo", "corto", "manual"];
export const ORDENES_PODCASTS: Orden[] = ["nuevo", "antiguo", "az", "za"];

export function ordenarNovedades(eps: Episode[], orden: Orden, manual: number[]): Episode[] {
  const nuevo = [...eps].sort((a, b) => b.pub_date - a.pub_date || b.id - a.id);
  const t = (e: Episode) => e.title.toLowerCase();
  switch (orden) {
    case "nuevo": return nuevo;
    case "antiguo": return nuevo.reverse();
    case "az": return [...eps].sort((a, b) => t(a).localeCompare(t(b), "es"));
    case "za": return [...eps].sort((a, b) => t(b).localeCompare(t(a), "es"));
    case "largo": return [...eps].sort((a, b) => b.duration_sec - a.duration_sec || b.pub_date - a.pub_date);
    case "corto": return [...eps].sort((a, b) => a.duration_sec - b.duration_sec || b.pub_date - a.pub_date);
    case "manual": {
      const pos = new Map(manual.map((id, i) => [id, i]));
      // Los que llegan nuevos y no están en tu orden, arriba
      return [...nuevo.filter((e) => !pos.has(e.id)), ...nuevo.filter((e) => pos.has(e.id)).sort((a, b) => pos.get(a.id)! - pos.get(b.id)!)];
    }
  }
}

export function ordenarPodcasts(ps: Podcast[], orden: Orden): Podcast[] {
  const ult = (p: Podcast) => p.latest ?? 0;
  const t = (p: Podcast) => p.title.toLowerCase();
  switch (orden) {
    case "nuevo": return [...ps].sort((a, b) => ult(b) - ult(a));
    case "antiguo": return [...ps].sort((a, b) => ult(a) - ult(b));
    case "za": return [...ps].sort((a, b) => t(b).localeCompare(t(a), "es"));
    default: return [...ps].sort((a, b) => t(a).localeCompare(t(b), "es"));
  }
}

/** Mete el orden de lo que se ve en el orden completo: solo cambian los huecos que ocupaban esos episodios. */
export function fusionar(guardado: number[], visibles: number[]): number[] {
  const set = new Set(visibles), ya = new Set(guardado);
  const base = [...visibles.filter((id) => !ya.has(id)), ...guardado];
  const it = visibles[Symbol.iterator]();
  const res = base.map((id) => (set.has(id) ? (it.next().value as number) : id));
  return [...new Set(res)].slice(0, 3000);
}

export function leerGuardado<T extends string>(clave: string, validos: T[], defecto: T): T {
  const v = localStorage.getItem(clave) as T | null;
  return v && validos.includes(v) ? v : defecto;
}
export const leerManual = (): number[] => {
  try { return (JSON.parse(localStorage.getItem("ordenManual") ?? "[]") as unknown[]).filter((x): x is number => typeof x === "number"); } catch { return []; }
};
export const guardarManual = (ids: number[]) => localStorage.setItem("ordenManual", JSON.stringify(ids));

/**
 * Arrastrar filas por su asa (ratón o dedo): mientras arrastras, la fila «flota» (levantada, con sombra) y sigue al
 * puntero, y las demás se apartan con una animación suave; el orden de `items` cambia en directo.
 * Al soltar se llama a `alSoltar` con los ids ya ordenados. Las filas deben llevar `data-id`.
 */
export function useArrastrar<T extends { id: number }>(items: T[], alSoltar: (ids: number[]) => void) {
  const [trabajo, setTrabajo] = useState<T[] | null>(null);
  const [activo, setActivo] = useState<number | null>(null);
  const ref = useRef<T[] | null>(null);
  const ul = useRef<HTMLElement | null>(null);
  const fin = useRef(alSoltar);
  fin.current = alSoltar;
  const puntero = useRef(0);        // y del puntero
  const agarre = useRef(0);         // distancia entre el puntero y el borde de arriba de la fila al agarrarla
  const tops = useRef(new Map<number, number>()); // posición de cada fila antes del último cambio de orden

  const filas = () => ([...(ul.current?.children ?? [])] as HTMLElement[]);
  const medir = () => { tops.current = new Map(filas().map((f) => [Number(f.dataset.id), f.getBoundingClientRect().top])); };

  /** La fila agarrada sigue al puntero, levantada. */
  const seguir = (id: number) => {
    const f = filas().find((x) => Number(x.dataset.id) === id);
    if (!f) return;
    f.style.transition = "none";
    f.style.transform = "";
    const natural = f.getBoundingClientRect().top;
    f.style.transform = `translateY(${puntero.current - agarre.current - natural}px) scale(1.02)`;
  };

  const empezar = useCallback((id: number, ev: React.PointerEvent<HTMLElement>) => {
    const lista = ev.currentTarget.closest("ul");
    const fila = ev.currentTarget.closest("li");
    if (!lista || !fila) return;
    ev.preventDefault();
    ul.current = lista;
    ref.current = items;
    puntero.current = ev.clientY;
    agarre.current = ev.clientY - fila.getBoundingClientRect().top;
    medir();
    setTrabajo(items);
    setActivo(id);
  }, [items]);

  // Tras cada cambio de orden: las demás filas deslizan desde donde estaban hasta su sitio nuevo (FLIP)
  useLayoutEffect(() => {
    if (activo === null || !ul.current) return;
    const nuevos = new Map<number, number>();
    for (const f of filas()) {
      const fid = Number(f.dataset.id);
      const top = f.getBoundingClientRect().top;
      nuevos.set(fid, top);
      if (fid === activo) continue;
      const antes = tops.current.get(fid);
      if (antes !== undefined && Math.abs(antes - top) > 1) {
        f.style.transition = "none";
        f.style.transform = `translateY(${antes - top}px)`;
        void f.offsetHeight;
        f.style.transition = "transform .2s ease";
        f.style.transform = "";
      }
    }
    tops.current = nuevos;
    seguir(activo);
  }, [trabajo, activo]);

  // Mientras se arrastra se escucha en la ventana: al recolocar las filas el navegador puede soltar el puntero del asa
  useEffect(() => {
    if (activo === null) return;
    const mover = (ev: PointerEvent) => {
      if (!ref.current || !ul.current) return;
      puntero.current = ev.clientY;
      const lis = filas();
      const actual = ref.current.findIndex((e) => e.id === activo);
      const y = ev.clientY;
      // Se decide con el centro de la fila agarrada, comparado con el sitio natural de las demás
      const centro = y - agarre.current + (lis[actual]?.offsetHeight ?? 0) / 2;
      let destino = actual;
      lis.forEach((f, i) => {
        if (i === actual) return;
        const r = f.getBoundingClientRect();
        const mitad = r.top + r.height / 2;
        if (i > actual && centro > mitad) destino = Math.max(destino, i);
        if (i < actual && centro < mitad) destino = Math.min(destino, i);
      });
      if (destino !== actual) {
        const nuevo = [...ref.current];
        nuevo.splice(destino, 0, nuevo.splice(actual, 1)[0]);
        ref.current = nuevo;
        setTrabajo(nuevo);
      } else seguir(activo);
      if (y < 80) window.scrollBy(0, -14);
      else if (y > window.innerHeight - 160) window.scrollBy(0, 14);
    };
    const soltar = () => {
      const ids = ref.current?.map((e) => e.id);
      // La fila se posa en su sitio con una transición corta
      for (const f of filas()) { f.style.transition = "transform .18s ease"; f.style.transform = ""; }
      const lista = ul.current;
      setTimeout(() => lista && ([...lista.children] as HTMLElement[]).forEach((f) => { f.style.transition = ""; }), 220);
      ref.current = null; ul.current = null;
      setActivo(null); setTrabajo(null);
      if (ids) fin.current(ids);
    };
    window.addEventListener("pointermove", mover);
    window.addEventListener("pointerup", soltar);
    window.addEventListener("pointercancel", soltar);
    return () => {
      window.removeEventListener("pointermove", mover);
      window.removeEventListener("pointerup", soltar);
      window.removeEventListener("pointercancel", soltar);
    };
  }, [activo]);

  return { items: trabajo ?? items, activo, asa: (id: number) => ({ onPointerDown: (e: React.PointerEvent<HTMLElement>) => empezar(id, e) }) };
}
