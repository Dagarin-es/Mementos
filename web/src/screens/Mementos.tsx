import { api } from "../api";
import { PantallaMementos, acentoDeIcono } from "../mementos/Pantalla";
import { useTema } from "../theme";

/** Comparte la imagen si el navegador sabe; si no, la descarga. */
async function compartir(png: string) {
  // Sin fetch(): la política de seguridad del servidor no deja pedir direcciones data:
  const bytes = Uint8Array.from(atob(png.slice(png.indexOf(",") + 1)), (c) => c.charCodeAt(0));
  const fichero = new File([bytes], "mementos.png", { type: "image/png" });
  // En el móvil, el menú de compartir; en el ordenador (o si falla), se descarga
  if (matchMedia("(pointer: coarse)").matches && navigator.canShare?.({ files: [fichero] })) {
    try { await navigator.share({ files: [fichero] }); return; }
    catch (e) { if ((e as Error).name === "AbortError") return; }
  }
  const a = document.createElement("a");
  a.href = png; a.download = fichero.name; a.click();
}

/** Las carátulas de otros sitios se piden al servidor, que sí puede leerlas. */
async function traer(url: string): Promise<string | false> {
  if (url.startsWith("data:") || new URL(url, location.href).origin === location.origin) return false;
  const r = await fetch("/api/imagen?u=" + encodeURIComponent(url));
  if (!r.ok) return false;
  const blob = await r.blob();
  return new Promise((ok) => { const l = new FileReader(); l.onload = () => ok(String(l.result)); l.onerror = () => ok(false); l.readAsDataURL(blob); });
}

export function Mementos({ user }: { user: string }) {
  const tema = useTema();
  return <PantallaMementos fuente={api.mementos} acento={acentoDeIcono(tema.icono)} compartir={compartir} nombre={user} traer={traer} />;
}
