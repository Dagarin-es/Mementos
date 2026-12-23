// La imagen para compartir: una foto larga de las fichas que se están viendo, con su encabezado. Igual en la web y en la app.
import { domToPng } from "modern-screenshot";

const VACIA = "data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7";

/** `traer` convierte una dirección de imagen en `data:` (la app lo hace por fuera del navegador). */
export async function imagenLarga(nodo: HTMLElement, traer?: (url: string) => Promise<string | false>): Promise<string> {
  await document.fonts.ready;
  nodo.classList.add("m-captura");
  try {
    await new Promise((ok) => requestAnimationFrame(() => requestAnimationFrame(ok)));
    const alto = nodo.scrollHeight, ancho = nodo.scrollWidth;
    // Los lienzos tienen un tope: cuanto más larga, algo menos de resolución
    const scale = Math.min(1080 / ancho, 16000 / alto);
    return await domToPng(nodo, {
      scale, backgroundColor: "#0B1020", fetch: { placeholderImage: VACIA }, fetchFn: traer,
      filter: (n) => !(n instanceof HTMLElement && n.classList.contains("m-compartir")),
    });
  } finally {
    nodo.classList.remove("m-captura");
  }
}
