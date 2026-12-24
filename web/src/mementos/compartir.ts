// La imagen para compartir: la pantalla de la historia que se está viendo. Igual en la web y en la app.
import { domToPng } from "modern-screenshot";

const VACIA = "data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7";

/** `traer` convierte una dirección de imagen en `data:` (la app lo hace por fuera del navegador). */
export async function imagenPantalla(nodo: HTMLElement, traer?: (url: string) => Promise<string | false>): Promise<string> {
  await document.fonts.ready;
  nodo.classList.add("m-captura");
  try {
    await new Promise((ok) => requestAnimationFrame(() => requestAnimationFrame(ok)));
    const scale = 1080 / nodo.clientWidth;
    return await domToPng(nodo, {
      width: nodo.clientWidth, height: nodo.clientHeight, scale, backgroundColor: "#0B1020", fetch: { placeholderImage: VACIA }, fetchFn: traer,
      filter: (n) => !(n instanceof HTMLElement && n.classList.contains("m-compartir")),
    });
  } finally {
    nodo.classList.remove("m-captura");
  }
}
