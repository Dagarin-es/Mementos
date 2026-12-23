// Animaciones al ir bajando: cada cosa entra cuando llega a la pantalla. No dejan estilos puestos, así que no salen en la foto.
const QUE: [string, Keyframe[], number][] = [
  [".m-pol", [{ opacity: 0, translate: "0 -70px", scale: 1.18, transform: "rotate(9deg)" }, { opacity: 1, translate: "0 0", scale: 1, transform: "rotate(0deg)" }], 620],
  [".m-puesto, .m-sumario, .m-parada", [{ opacity: 0, translate: "-60px 0" }, { opacity: 1, translate: "0 0" }], 480],
  [".m-entrada, .m-ficha, .m-ticket, .m-tira, .m-casete", [{ opacity: 0, translate: "70px 0", transform: "rotate(3deg)" }, { opacity: 1, translate: "0 0", transform: "rotate(0deg)" }], 560],
  [".m-nota, .m-exclusiva", [{ opacity: 0, scale: 1.8 }, { opacity: 1, scale: 1 }], 420],
  [".m-mes, .m-minis > div, .m-lomo, .m-etq, .m-leyenda span, .m-digito", [{ opacity: 0, scale: 0.3 }, { opacity: 1, scale: 1.08, offset: 0.7 }, { opacity: 1, scale: 1 }], 440],
  [".m-barra i", [{ transform: "scaleX(0)", transformOrigin: "left" }, { transform: "scaleX(1)", transformOrigin: "left" }], 800],
  [".m-dias i, .m-peana", [{ transform: "scaleY(0)", transformOrigin: "bottom" }, { transform: "scaleY(1)", transformOrigin: "bottom" }], 700],
  [".m-cabeza, .m-texto", [{ opacity: 0, translate: "0 30px" }, { opacity: 1, translate: "0 0" }], 500],
];

/** Las cifras grandes suben desde cero. */
function contar(n: HTMLElement) {
  const t = n.firstChild;
  if (!t || t.nodeType !== Node.TEXT_NODE || n.childNodes.length !== 1 || !/^\d{1,3}(\.\d{3})*$/.test(t.nodeValue ?? "")) return () => {};
  const fin = t.nodeValue!, v = Number(fin.replace(/\./g, ""));
  let id = 0, empieza = 0;
  const paso = (ahora: number) => {
    empieza ||= ahora;
    const x = Math.min(1, (ahora - empieza) / 900);
    t.nodeValue = x >= 1 ? fin : String(Math.round(v * (1 - (1 - x) ** 3))).replace(/\B(?=(\d{3})+(?!\d))/g, ".");
    if (x < 1) id = requestAnimationFrame(paso);
  };
  return Object.assign(() => { cancelAnimationFrame(id); t.nodeValue = fin; }, { ya: () => { id = requestAnimationFrame(paso); } });
}

export function animar(raiz: HTMLElement): () => void {
  if (matchMedia("(prefers-reduced-motion: reduce)").matches || !("IntersectionObserver" in window) || !raiz.animate) return () => {};
  const pendientes = new Map<Element, (() => void)[]>();
  const fin: (() => void)[] = [];
  const ver = new IntersectionObserver((l) => {
    let k = 0;
    for (const x of l) {
      if (!x.isIntersecting) continue;
      const retraso = k++ * 90;
      const hacer = pendientes.get(x.target) ?? [];
      setTimeout(() => hacer.forEach((f) => f()), retraso);
      ver.unobserve(x.target);
      pendientes.delete(x.target);
    }
  }, { rootMargin: "0px 0px -6% 0px" });
  const apuntar = (el: Element, f: () => void) => { pendientes.set(el, [...(pendientes.get(el) ?? []), f]); ver.observe(el); };
  for (const [sel, kf, ms] of QUE) for (const el of raiz.querySelectorAll<HTMLElement>(sel)) {
    const a = el.animate(kf, { duration: ms, easing: "cubic-bezier(.2,.8,.3,1)", fill: "both" });
    a.pause();
    a.onfinish = () => a.cancel();
    fin.push(() => a.cancel());
    // Lo que se escala desde 0 no «se ve»: se vigila su caja
    apuntar(sel === ".m-barra i" || sel === ".m-dias i, .m-peana" ? el.parentElement! : el, () => a.play());
  }
  for (const el of raiz.querySelectorAll<HTMLElement>(".m-grande")) {
    const c = contar(el) as (() => void) & { ya?: () => void };
    if (c.ya) { fin.push(c); apuntar(el, c.ya); }
  }
  return () => { ver.disconnect(); fin.forEach((f) => f()); pendientes.clear(); };
}
