// La pantalla Mementos dentro de la app de Android (WebView). Los datos los da la app: funciona sin servidor.
// Se empaqueta con `npm run build:app -w web` en app/src/main/assets/mementos.html.
import { createRoot } from "react-dom/client";
import { PantallaMementos, acentoDeIcono } from "./Pantalla";
import type { Datos } from "./calculo";
import type { PuertoDiario } from "./Diario";
import type { CancionV, PuertoVideo } from "./VideoPanel";

declare global {
  interface Window {
    Mementos: { pedir(id: number, desde: string, hasta: string): void; compartir(png: string): void; icono(): string; oscuro(): boolean; nombre(): string; imagen(url: string): string;
      guardarNota(dia: string, texto: string): void; abrir(tipo: string, id: string, clase: string): void; atras(si: boolean): void; sonar(id: string, titulo: string, artista: string): void;
      hayMusica(): boolean; buscar(id: number, q: string): void; videoInicio(): void; videoTrozo(b64: string): boolean; videoFin(accion: string): string; historia(abierta: boolean): void };
    mementosAtras(): void;
    mementosBusqueda(id: number, canciones: CancionV[] | null): void;
    mementosDatos(id: number, datos: Datos | null, error?: string): void;
    mementosListo(id: number): void;
  }
}

const esperando = new Map<number, { ok: (d: Datos) => void; mal: (e: Error) => void }>();
let n = 0;
window.mementosAtras = () => { dispatchEvent(new Event("mementos-atras")); };
window.mementosDatos = (id, datos, error) => {
  const e = esperando.get(id);
  esperando.delete(id);
  if (datos) e?.ok(datos);
  else e?.mal(new Error(error || "No se han podido leer los datos"));
};
window.mementosListo = (id) => {
  fetch("https://datos.mementos/" + id).then((r) => (r.ok ? (r.json() as Promise<Datos>) : Promise.reject(new Error())))
    .then((d) => window.mementosDatos(id, d), () => window.mementosDatos(id, null, "No se han podido leer los datos"));
};
const fuente = (desde: number, hasta: number) => new Promise<Datos>((ok, mal) => {
  esperando.set(++n, { ok, mal });
  window.Mementos.pedir(n, String(desde), String(hasta));
});

const buscando = new Map<number, (l: CancionV[] | null) => void>();
window.mementosBusqueda = (id, l) => { buscando.get(id)?.(l); buscando.delete(id); };
const base64 = (b: Blob) => new Promise<string>((ok, mal) => { const l = new FileReader(); l.onload = () => ok(String(l.result).split(",")[1] ?? ""); l.onerror = () => mal(new Error("No se ha podido leer el vídeo")); l.readAsDataURL(b); });
const video: PuertoVideo = {
  hayMusica: window.Mementos.hayMusica(),
  buscar: (q) => new Promise((ok, mal) => { buscando.set(++n, (l) => (l ? ok(l) : mal(new Error("Sin conexión")))); window.Mementos.buscar(n, q); }),
  // La app sirve la canción en esta dirección, que no sale a internet
  audio: async (id) => { const r = await fetch("https://cancion.mementos/" + encodeURIComponent(id)); if (!r.ok) throw new Error("sin canción"); return r.arrayBuffer(); },
  acciones: [{ id: "instagram", nombre: "Instagram" }, { id: "guardar", nombre: "Guardar vídeo" }],
  entregar: async (b, accion) => {
    window.Mementos.videoInicio();
    const TROZO = 750_000;
    for (let i = 0; i < b.size; i += TROZO) if (!window.Mementos.videoTrozo(await base64(b.slice(i, i + TROZO)))) throw new Error("No hay sitio para guardar el vídeo");
    return window.Mementos.videoFin(accion) || undefined;
  },
};

document.documentElement.classList.toggle("dark", window.Mementos.oscuro());
const diario: PuertoDiario = {
  guardarNota: (dia, texto) => window.Mementos.guardarNota(dia, texto),
  abrir: (d) => window.Mementos.abrir(d.tipo, String(d.id), d.clase),
  sonar: (c) => window.Mementos.sonar(c.id, c.titulo, c.artista),
  hondo: (si) => window.Mementos.atras(si),
};
createRoot(document.getElementById("root")!).render(
  <PantallaMementos alVer={(v) => window.Mementos.historia(v)} fuente={fuente} acento={acentoDeIcono(window.Mementos.icono())} compartir={(png) => window.Mementos.compartir(png)}
    nombre={window.Mementos.nombre()} video={video} diario={diario} traer={async (url) => window.Mementos.imagen(url) || false} />,
);
