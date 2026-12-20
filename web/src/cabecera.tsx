// La cabecera de la web: logo, título de la sección con su icono y, a la derecha, las acciones de la pantalla (lista/mosaico, actualizar, añadir)
// antes de Ajustes. Cada pantalla pone sus botones con <CabAcciones>…</CabAcciones> y salen en ese hueco de la cabecera.
import { createPortal } from "react-dom";
import { useSyncExternalStore, type ReactNode } from "react";

let hueco: HTMLElement | null = null;
const oyentes = new Set<() => void>();
export const huecoRef = (el: HTMLElement | null) => { hueco = el; oyentes.forEach((f) => f()); };
const suscribir = (f: () => void) => { oyentes.add(f); return () => oyentes.delete(f); };

export function CabAcciones({ children }: { children: ReactNode }) {
  const el = useSyncExternalStore(suscribir, () => hueco);
  return el ? createPortal(children, el) : null;
}
