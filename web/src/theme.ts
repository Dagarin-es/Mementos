// Tema: claro/oscuro/sistema y el icono elegido (que fija el color de acento: botones de play, pestañas…).
import { useSyncExternalStore } from "react";

export type Modo = "sistema" | "claro" | "oscuro";
export interface Icono { id: string; nombre: string; fondo: string }
/** Los cinco iconos de Mementos (los mismos que la app de Android). El primero es el de serie. */
export const ICONOS: Icono[] = [
  { id: "2", nombre: "Ámbar", fondo: "#F0B33C" },
  { id: "1", nombre: "Verde", fondo: "#1F5F5B" },
  { id: "2a", nombre: "Oscuro", fondo: "#1B1B1F" },
  { id: "2b", nombre: "Ciruela", fondo: "#7A3E5C" },
  { id: "2c", nombre: "Índigo", fondo: "#1E1B4B" },
];

const K_MODO = "mementos-modo";
const K_ICONO = "mementos-icono";
const media = window.matchMedia("(prefers-color-scheme: dark)");
const listeners = new Set<() => void>();

let modo: Modo = (localStorage.getItem(K_MODO) as Modo) || "sistema";
let icono: string = ICONOS.some((i) => i.id === localStorage.getItem(K_ICONO)) ? localStorage.getItem(K_ICONO)! : "2";
let snap = { modo, icono, oscuro: false };

function apply() {
  const oscuro = modo === "oscuro" || (modo === "sistema" && media.matches);
  const html = document.documentElement;
  html.classList.toggle("dark", oscuro);
  html.dataset.icono = icono;
  const href = `/iconos/${icono}.svg`;
  document.querySelectorAll<HTMLLinkElement>('link[rel="icon"]').forEach((l) => (l.href = href));
  const accent = getComputedStyle(html).getPropertyValue("--bg").trim();
  document.querySelector('meta[name="theme-color"]')?.setAttribute("content", accent || ICONOS.find((i) => i.id === icono)!.fondo);
  snap = { modo, icono, oscuro };
  listeners.forEach((l) => l());
}
media.addEventListener("change", apply);
apply();

export function setModo(m: Modo) { modo = m; localStorage.setItem(K_MODO, m); apply(); }
export function setIcono(id: string) { icono = id; localStorage.setItem(K_ICONO, id); apply(); }
export const useTema = () => useSyncExternalStore((l) => (listeners.add(l), () => listeners.delete(l)), () => snap);
export const iconoUrl = (id: string) => `/iconos/${id}.svg`;
