import { useEffect, useRef, useState, type ReactNode } from "react";

/** Abre la ventana de cambios desde cualquier sitio. */
export const abrirCambios = () => window.dispatchEvent(new Event("mementos:cambios"));

/** **negrita** y `código` dentro de una línea. */
function linea(t: string): ReactNode[] {
  return t.split(/(\*\*[^*]+\*\*|`[^`]+`)/g).filter(Boolean).map((x, i) =>
    x.startsWith("**") ? <strong key={i}>{x.slice(2, -2)}</strong> : x.startsWith("`") ? <code key={i}>{x.slice(1, -1)}</code> : x);
}

/** Los cambios de cada versión (CHANGELOG.md), en una ventana de la propia web. */
export function CambiosHost() {
  const [abierto, setAbierto] = useState(false);
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const f = () => setAbierto(true);
    window.addEventListener("mementos:cambios", f);
    return () => window.removeEventListener("mementos:cambios", f);
  }, []);
  useEffect(() => { const d = ref.current; if (d && abierto && !d.open) d.showModal(); }, [abierto]);
  if (!abierto) return null;
  const filas = __CHANGELOG__.split("\n");
  return (
    <dialog ref={ref} className="modal cambios" onClose={() => setAbierto(false)} onClick={(e) => { if (e.target === ref.current) ref.current?.close(); }}>
      <h2>Cambios · Mementos {__APP_VERSION__}</h2>
      <div className="modal-body">
        {filas.length < 3 ? <p className="muted">No hay changelog en esta instalación.</p> : filas.map((f, i) =>
          f.startsWith("## ") ? <h3 key={i}>{f.slice(3)}</h3>
          : f.startsWith("- ") ? <p key={i} className="cambios-li">{linea(f.slice(2))}</p>
          : null)}
      </div>
      <div className="modal-actions"><button type="button" className="primary" onClick={() => ref.current?.close()}>Cerrar</button></div>
    </dialog>
  );
}
