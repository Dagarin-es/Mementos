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

export function Mementos() {
  const tema = useTema();
  return <PantallaMementos fuente={api.mementos} acento={acentoDeIcono(tema.icono)} compartir={compartir} />;
}
