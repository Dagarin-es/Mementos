// Ordenar Novedades y Podcasts, y el orden que deja el usuario al arrastrar (se guarda en este navegador).
import { useCallback, useEffect, useRef, useState } from "react";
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
 * Arrastrar filas por su asa (ratón o dedo): mientras arrastras, el orden de `items` cambia en directo;
 * al soltar se llama a `alSoltar` con los ids ya ordenados.
 */
export function useArrastrar<T extends { id: number }>(items: T[], alSoltar: (ids: number[]) => void) {
  const [trabajo, setTrabajo] = useState<T[] | null>(null);
  const [activo, setActivo] = useState<number | null>(null);
  const ref = useRef<T[] | null>(null);
  const ul = useRef<HTMLElement | null>(null);
  const fin = useRef(alSoltar);
  fin.current = alSoltar;

  const empezar = useCallback((id: number, ev: React.PointerEvent<HTMLElement>) => {
    const lista = ev.currentTarget.closest("ul");
    if (!lista) return;
    ev.preventDefault();
    ul.current = lista;
    ref.current = items;
    setTrabajo(items);
    setActivo(id);
  }, [items]);

  // Mientras se arrastra se escucha en la ventana: al recolocar las filas el navegador puede soltar el puntero del asa
  useEffect(() => {
    if (activo === null) return;
    const mover = (ev: PointerEvent) => {
      if (!ref.current || !ul.current) return;
      const filas = [...ul.current.children] as HTMLElement[];
      const actual = ref.current.findIndex((e) => e.id === activo);
      const y = ev.clientY;
      let destino = filas.findIndex((f) => { const r = f.getBoundingClientRect(); return y >= r.top && y < r.bottom; });
      if (destino < 0) destino = y < filas[0].getBoundingClientRect().top ? 0 : filas.length - 1;
      if (destino !== actual) {
        const nuevo = [...ref.current];
        nuevo.splice(destino, 0, nuevo.splice(actual, 1)[0]);
        ref.current = nuevo;
        setTrabajo(nuevo);
      }
      if (y < 80) window.scrollBy(0, -14);
      else if (y > window.innerHeight - 160) window.scrollBy(0, 14);
    };
    const soltar = () => {
      const ids = ref.current?.map((e) => e.id);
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
