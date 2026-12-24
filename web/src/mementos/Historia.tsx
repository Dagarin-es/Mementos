// Mementos: las plantillas, una por pantalla. Se pasa tocando, deslizando o con las flechas.
import { useEffect, useLayoutEffect, useRef, useState, type ReactNode, type RefObject } from "react";
import { animar } from "./animar";

const BASE = 390;

/** Una pantalla: la plantilla se dibuja a 390 de ancho y se ajusta para que quepa entera. */
function Diapo({ clase, children }: { clase: string; children: ReactNode }) {
  const caja = useRef<HTMLDivElement>(null);
  const dentro = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    const c = caja.current!, d = dentro.current!;
    let pendiente = 0, ultimo = "";
    const ajustar = () => {
      pendiente = 0;
      const hoja = d.firstElementChild as HTMLElement | null;
      const W = c.clientWidth, H = c.clientHeight;
      if (!hoja || !W || !H) return;
      let s = W / BASE;
      for (let i = 0; i < 5; i++) {
        d.style.width = `${W / s}px`;
        hoja.style.minHeight = "0px";
        const alto = hoja.offsetHeight;
        if (alto * s <= H + 1) break;
        s = H / alto;
      }
      hoja.style.minHeight = `${H / s}px`;
      d.style.transform = `scale(${s})`;
      ultimo = `${W}x${H}`;
    };
    const pedir = () => { pendiente ||= requestAnimationFrame(ajustar); };
    ajustar();
    const tam = new ResizeObserver(() => { if (`${c.clientWidth}x${c.clientHeight}` !== ultimo) pedir(); });
    tam.observe(c);
    // Cambia lo que hay dentro (se toca una plantilla, llegan las letras): se vuelve a ajustar
    const cambios = new MutationObserver(pedir);
    cambios.observe(d, { childList: true, subtree: true });
    void document.fonts.ready.then(pedir);
    return () => { tam.disconnect(); cambios.disconnect(); cancelAnimationFrame(pendiente); };
  }, []);
  return <div className={`m-diapo ${clase}`} ref={caja}><div className="m-encaje" ref={dentro}>{children}</div></div>;
}

export interface Mando { quieta: () => HTMLElement | null }

export function Historia({ paginas, botones, pausada, salir, raiz, mando }: {
  paginas: ReactNode[]; botones: ReactNode; pausada: boolean; salir: () => void; raiz: RefObject<HTMLDivElement | null>; mando: RefObject<Mando | null>;
}) {
  const [n, setN] = useState(0);
  const [eje, setEje] = useState<"x" | "y">("x");
  const parar = useRef<() => void>(() => {});
  const toque = useRef<{ x: number; y: number } | null>(null);
  const ir = (k: number, e: "x" | "y" = "x") => { setEje(e); setN(Math.max(0, Math.min(paginas.length - 1, k))); };
  const activa = () => raiz.current?.children[n] as HTMLElement | undefined;

  mando.current = { quieta: () => { parar.current(); return activa() ?? null; } };
  useEffect(() => {
    const el = activa();
    if (el) parar.current = animar(el);
    return () => parar.current();
  }, [n]);
  useEffect(() => {
    if (pausada) return;
    const tecla = (e: KeyboardEvent) => {
      const m = ({ ArrowRight: [1, "x"], ArrowLeft: [-1, "x"], ArrowDown: [1, "y"], ArrowUp: [-1, "y"], PageDown: [1, "y"], PageUp: [-1, "y"], " ": [1, "x"] } as const)[e.key as "ArrowRight"];
      if (m && !(e.target as HTMLElement).closest("button, input")) { e.preventDefault(); ir(n + m[0], m[1]); }
      else if (e.key === "Escape") salir();
    };
    addEventListener("keydown", tecla);
    return () => removeEventListener("keydown", tecla);
  });

  return (
    <div className="m-historia">
      <div className="m-avance" role="progressbar" aria-valuemin={1} aria-valuemax={paginas.length} aria-valuenow={n + 1}>{paginas.map((_, i) => <i key={i} className={i <= n ? "is-on" : ""} />)}</div>
      {botones}
      <div className="m-escenario"
        onPointerDown={(e) => { toque.current = { x: e.clientX, y: e.clientY }; }}
        onPointerMove={(e) => {
          const t = toque.current;
          if (t && Math.hypot(e.clientX - t.x, e.clientY - t.y) > 12) e.currentTarget.setPointerCapture(e.pointerId);
        }}
        onDragStart={(e) => e.preventDefault()}
        onPointerUp={(e) => {
          const t = toque.current;
          toque.current = null;
          if (!t) return;
          const dx = e.clientX - t.x, dy = e.clientY - t.y;
          if (Math.max(Math.abs(dx), Math.abs(dy)) >= 30) return Math.abs(dx) > Math.abs(dy) ? ir(n + (dx < 0 ? 1 : -1), "x") : ir(n + (dy < 0 ? 1 : -1), "y");
          if ((e.target as HTMLElement).closest("button, a, input")) return;
          const r = e.currentTarget.getBoundingClientRect();
          ir(n + (e.clientX - r.left < r.width * 0.3 ? -1 : 1));
        }}
        onPointerCancel={() => { toque.current = null; }}>
        <div className={`m-hojas en-${eje}`} ref={raiz}>
          {paginas.map((p, i) => <Diapo key={i} clase={i === n ? "is-on" : i < n ? "antes" : "despues"}>{p}</Diapo>)}
        </div>
        <button type="button" className="m-flecha izq" aria-label="Anterior" disabled={n === 0} onClick={() => ir(n - 1)}>‹</button>
        <button type="button" className="m-flecha der" aria-label="Siguiente" disabled={n === paginas.length - 1} onClick={() => ir(n + 1)}>›</button>
      </div>
    </div>
  );
}
