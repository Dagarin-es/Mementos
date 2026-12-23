// La pantalla Mementos dentro de la app de Android (WebView). Los datos los da la app: funciona sin servidor.
// Se empaqueta con `npm run build:app -w web` en app/src/main/assets/mementos.html.
import { createRoot } from "react-dom/client";
import { PantallaMementos, acentoDeIcono } from "./Pantalla";
import type { Datos } from "./calculo";

declare global {
  interface Window {
    Mementos: { pedir(id: number, desde: string, hasta: string): void; compartir(png: string): void; icono(): string; oscuro(): boolean; nombre(): string; imagen(url: string): string };
    mementosDatos(id: number, datos: Datos | null, error?: string): void;
  }
}

const esperando = new Map<number, { ok: (d: Datos) => void; mal: (e: Error) => void }>();
let n = 0;
window.mementosDatos = (id, datos, error) => {
  const e = esperando.get(id);
  esperando.delete(id);
  if (datos) e?.ok(datos);
  else e?.mal(new Error(error || "No se han podido leer los datos"));
};
const fuente = (desde: number, hasta: number) => new Promise<Datos>((ok, mal) => {
  esperando.set(++n, { ok, mal });
  window.Mementos.pedir(n, String(desde), String(hasta));
});

document.documentElement.classList.toggle("dark", window.Mementos.oscuro());
createRoot(document.getElementById("root")!).render(
  <PantallaMementos fuente={fuente} acento={acentoDeIcono(window.Mementos.icono())} compartir={(png) => window.Mementos.compartir(png)}
    nombre={window.Mementos.nombre()} traer={async (url) => window.Mementos.imagen(url) || false} />,
);
