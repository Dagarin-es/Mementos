// Reordenar arrastrando un asa (puntitos). Sin dependencias: eventos de puntero, vale con ratón y con dedo.
import { useRef, useState, type PointerEvent as PE } from "react";

export const ASA_ICONO = (
  <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
    {[8, 12, 16].map((y) => [9, 15].map((x) => <circle key={`${x}${y}`} cx={x} cy={y} r="1.4" />))}
  </svg>
);

/**
 * Devuelve, para una lista de filas (`<li>` hijas directas de `contenedor`), lo necesario para arrastrar con un asa.
 * `alSoltar(desde, hasta)` se llama con las posiciones dentro de la lista.
 */
export function useReordenar(alSoltar: (desde: number, hasta: number) => void) {
  const cont = useRef<HTMLElement | null>(null);
  const [arr, setArr] = useState<{ desde: number; hasta: number; dy: number } | null>(null);
  const inicio = useRef(0);

  const destino = (y: number) => {
    const filas = Array.from(cont.current?.children ?? []) as HTMLElement[];
    let k = filas.length - 1;
    for (let i = 0; i < filas.length; i++) {
      const r = filas[i].getBoundingClientRect();
      if (y < r.top + r.height / 2) { k = i; break; }
    }
    return Math.max(0, k);
  };
  const asa = (i: number) => ({
    onPointerDown: (e: PE<HTMLElement>) => {
      e.preventDefault();
      (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
      inicio.current = e.clientY;
      setArr({ desde: i, hasta: i, dy: 0 });
    },
    onPointerMove: (e: PE<HTMLElement>) => {
      if (!arr) return;
      setArr({ desde: arr.desde, hasta: destino(e.clientY), dy: e.clientY - inicio.current });
    },
    onPointerUp: () => {
      if (!arr) return;
      const { desde, hasta } = arr;
      setArr(null);
      if (desde !== hasta) alSoltar(desde, hasta);
    },
    onPointerCancel: () => setArr(null),
    style: { touchAction: "none", cursor: arr ? "grabbing" : "grab" } as const,
  });
  const fila = (i: number) => ({
    className: arr ? (i === arr.desde ? "arrastrando" : i === arr.hasta ? (arr.hasta > arr.desde ? "suelta-abajo" : "suelta-arriba") : "") : "",
    style: arr && i === arr.desde ? { transform: `translateY(${arr.dy}px)` } : undefined,
  });
  return { ref: (el: HTMLElement | null) => { cont.current = el; }, asa, fila, arrastrando: arr !== null };
}

/** Mueve un elemento de `desde` a `hasta` (copia nueva). */
export function mover<T>(l: T[], desde: number, hasta: number): T[] {
  const n = [...l];
  const [x] = n.splice(desde, 1);
  n.splice(hasta, 0, x);
  return n;
}
