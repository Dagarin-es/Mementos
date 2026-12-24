// Las animaciones de cada pantalla de la historia: al entrar, cada cosa llega una detrás de otra.
// Van con la API de animaciones y no dejan estilos puestos, así que no salen en la foto ni en el vídeo.
const QUE: [string, Keyframe[], number][] = [
  [".m-pol", [{ opacity: 0, translate: "0 -60px", scale: 1.15, transform: "rotate(9deg)" }, { opacity: 1, translate: "0 0", scale: 1, transform: "rotate(0deg)" }], 620],
  [".m-puesto, .m-sumario, .m-parada", [{ opacity: 0, translate: "-60px 0" }, { opacity: 1, translate: "0 0" }], 480],
  [".m-entrada, .m-ficha, .m-ticket, .m-tira, .m-casete", [{ opacity: 0, translate: "70px 0", transform: "rotate(3deg)" }, { opacity: 1, translate: "0 0", transform: "rotate(0deg)" }], 560],
  [".m-nota, .m-exclusiva", [{ opacity: 0, scale: 1.8 }, { opacity: 1, scale: 1 }], 420],
  [".m-mes, .m-minis > div, .m-etq, .m-leyenda span, .m-digito, .m-mini-cal span", [{ opacity: 0, scale: 0.3 }, { opacity: 1, scale: 1.08, offset: 0.7 }, { opacity: 1, scale: 1 }], 440],
  [".m-barra i", [{ transform: "scaleX(0)", transformOrigin: "left" }, { transform: "scaleX(1)", transformOrigin: "left" }], 800],
  [".m-dias i, .m-peana, .m-lomo", [{ transform: "scaleY(0)", transformOrigin: "bottom" }, { transform: "scaleY(1)", transformOrigin: "bottom" }], 700],
  [".m-cabeza, .m-texto, .m-bloque, .m-hoja > div:not(.m-cabeza):not(.m-nota)", [{ opacity: 0, translate: "0 30px" }, { opacity: 1, translate: "0 0" }], 500],
];

/** Las cifras grandes suben desde cero. */
function contar(n: HTMLElement) {
  const t = n.firstChild;
  if (!t || t.nodeType !== Node.TEXT_NODE || n.childNodes.length !== 1 || !/^\d{1,3}(\.\d{3})*$/.test(t.nodeValue ?? "")) return null;
  const fin = t.nodeValue!, v = Number(fin.replace(/\./g, ""));
  let id = 0, empieza = 0;
  const paso = (ahora: number) => {
    empieza ||= ahora;
    const x = Math.min(1, (ahora - empieza) / 900);
    t.nodeValue = x >= 1 ? fin : String(Math.round(v * (1 - (1 - x) ** 3))).replace(/\B(?=(\d{3})+(?!\d))/g, ".");
    if (x < 1) id = requestAnimationFrame(paso);
  };
  id = requestAnimationFrame(paso);
  return () => { cancelAnimationFrame(id); t.nodeValue = fin; };
}

/** Anima una pantalla. Devuelve cómo dejarlo todo quieto y en su sitio. */
export function animar(raiz: HTMLElement): () => void {
  if (matchMedia("(prefers-reduced-motion: reduce)").matches || !raiz.animate) return () => {};
  const fin: (() => void)[] = [];
  const lista: [HTMLElement, Keyframe[], number][] = [];
  const vistos = new Set<HTMLElement>();
  for (const [sel, kf, ms] of QUE) for (const el of raiz.querySelectorAll<HTMLElement>(sel)) if (!vistos.has(el)) { vistos.add(el); lista.push([el, kf, ms]); }
  // En el orden en el que están en la pantalla
  lista.sort((a, b) => (a[0].compareDocumentPosition(b[0]) & Node.DOCUMENT_POSITION_FOLLOWING ? -1 : 1));
  const paso = Math.min(130, 1800 / Math.max(1, lista.length));
  lista.forEach(([el, kf, ms], i) => {
    const a = el.animate(kf, { duration: ms, delay: 150 + i * paso, easing: "cubic-bezier(.2,.8,.3,1)", fill: "backwards" });
    fin.push(() => a.cancel());
  });
  for (const el of raiz.querySelectorAll<HTMLElement>(".m-grande")) { const c = contar(el); if (c) fin.push(c); }
  return () => fin.forEach((f) => f());
}
