// Qué pestañas del menú inferior se ven. Se guarda en este navegador (cada dispositivo elige las suyas).
import { useSyncExternalStore } from "react";

export const TODAS = ["podcasts", "musica", "series", "peliculas", "libros", "mementos"] as const;
export type IdPestana = (typeof TODAS)[number];
const CLAVE = "mementos-pestanas";

function leer(): IdPestana[] {
  try {
    const v = JSON.parse(localStorage.getItem(CLAVE) ?? "null");
    // 0.19.1: la pestaña nueva «Mementos» sale activada una vez para quien ya había elegido pestañas
    if (Array.isArray(v) && !localStorage.getItem("mementos-pest-mementos")) { localStorage.setItem("mementos-pest-mementos", "1"); if (v.length) v.push("mementos"); localStorage.setItem(CLAVE, JSON.stringify(v)); }
    if (Array.isArray(v)) return TODAS.filter((t) => v.includes(t));
  } catch { /* se usan todas */ }
  return [...TODAS];
}
let actual = leer();
const oyentes = new Set<() => void>();

export function ponerPestanas(ids: IdPestana[]) {
  actual = TODAS.filter((t) => ids.includes(t));
  try { localStorage.setItem(CLAVE, JSON.stringify(actual)); } catch { /* sin almacenamiento */ }
  oyentes.forEach((f) => f());
}
export const usePestanas = () => useSyncExternalStore((f) => { oyentes.add(f); return () => oyentes.delete(f); }, () => actual);
