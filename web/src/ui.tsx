import { useEffect, useRef, useState, type ReactNode } from "react";
import { SortIcon } from "./icons";
import { ETIQUETAS, type Orden } from "./orden";

export function Cover({ src, alt, size }: { src: string | null | undefined; alt: string; size?: number }) {
  const style = size ? { width: size, height: size } : undefined;
  return src ? (
    <img className="cover" src={src} alt={alt} loading="lazy" style={style} referrerPolicy="no-referrer"
      onError={(e) => (e.currentTarget.style.visibility = "hidden")} />
  ) : (
    <div className="cover cover-empty" style={style} aria-label={alt}>{alt.slice(0, 1)}</div>
  );
}

/** Ventana modal con <dialog>. */
export function Modal({ title, onClose, children, actions, className, cabecera, icono }: { title: string; onClose: () => void; children: ReactNode; actions?: ReactNode; className?: string; cabecera?: ReactNode; icono?: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const d = ref.current!;
    d.showModal();
    // Sin anillo de enfoque en el primer botón (la confirmación sí enfoca el suyo)
    if (!d.classList.contains("confirm")) (document.activeElement as HTMLElement | null)?.blur();
    return () => d.close();
  }, []);
  return (
    <dialog ref={ref} className={`modal${className ? ` ${className}` : ""}`} onCancel={(e) => { e.preventDefault(); onClose(); }}>
      {cabecera ? <div className="modal-cab">{icono ? <h2 className="modal-titulo-grande">{icono}<span>{title}</span></h2> : <h2>{title}</h2>}{cabecera}</div> : icono ? <h2 className="modal-titulo-grande">{icono}<span>{title}</span></h2> : <h2>{title}</h2>}
      {children && <div className="modal-body">{children}</div>}
      <div className="modal-actions">{actions ?? <button onClick={onClose}>Cerrar</button>}</div>
    </dialog>
  );
}

export function Toast({ text, onDone }: { text: string; onDone: () => void }) {
  useEffect(() => {
    const t = setTimeout(onDone, 5000);
    return () => clearTimeout(t);
  }, [text, onDone]);
  return <div className="toast" role="status">{text}</div>;
}

/* ---------- Diálogo de confirmación propio (en lugar del confirm() del navegador) ---------- */
export interface Pregunta { titulo: string; texto?: string; aceptar?: string; peligro?: boolean }
let preguntar: (p: Pregunta) => Promise<boolean> = async () => false;

/** Pregunta con el diálogo de la app. Devuelve true si se acepta. */
export const confirmar = (p: Pregunta) => preguntar(p);

/** Se monta una vez (en App) y atiende las llamadas a confirmar(). */
export function ConfirmHost() {
  const [q, setQ] = useState<(Pregunta & { resolve: (ok: boolean) => void }) | null>(null);
  useEffect(() => {
    preguntar = (p) => new Promise((resolve) => setQ({ ...p, resolve }));
    return () => { preguntar = async () => false; };
  }, []);
  if (!q) return null;
  const done = (ok: boolean) => { q.resolve(ok); setQ(null); };
  return (
    <Modal title={q.titulo} onClose={() => done(false)} className="confirm" actions={<>
      <button className="glass-btn glass pill" onClick={() => done(false)}>Cancelar</button>
      <button className={q.peligro ? "danger-fill" : "primary"} autoFocus onClick={() => done(true)}>{q.aceptar ?? "Aceptar"}</button>
    </>}>
      {q.texto && <p className="muted">{q.texto}</p>}
    </Modal>
  );
}

/** Recuadro «CC»: el episodio trae subtítulos. */
export function CcBadge() {
  return <span className="cc-badge" title="Con subtítulos" aria-label="Con subtítulos">CC</span>;
}

/** Carátula con marco de cristal y reflejo. */
export function GlassCover({ src, alt, size }: { src: string | null | undefined; alt: string; size: number }) {
  return (
    <div className="glass-cover glass" style={{ width: size + 16, height: size + 16 }}>
      <Cover src={src} alt={alt} size={size} />
      <span className="glass-cover-shine" aria-hidden="true" />
    </div>
  );
}

/** Botón de cristal con el menú de ordenar. */
export function SortMenu<T extends string>({ opciones, valor, onPick, etiquetas }: { opciones: T[]; valor: T; onPick: (o: T) => void; etiquetas?: Partial<Record<T, string>> }) {
  const [abierto, setAbierto] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!abierto) return;
    const cerrar = (e: MouseEvent) => { if (!ref.current?.contains(e.target as Node)) setAbierto(false); };
    document.addEventListener("mousedown", cerrar);
    return () => document.removeEventListener("mousedown", cerrar);
  }, [abierto]);
  return (
    <div className="sortmenu" ref={ref}>
      <button className="glass-btn glass" onClick={() => setAbierto(!abierto)} aria-haspopup="menu" aria-expanded={abierto} title="Ordenar" aria-label="Ordenar"><SortIcon /></button>
      {abierto && (
        <ul className="menu glass" role="menu">
          {opciones.map((o) => (
            <li key={o}><button role="menuitemradio" aria-checked={o === valor} className={o === valor ? "on" : ""}
              onClick={() => { setAbierto(false); onPick(o); }}>{o === valor ? "✓ " : ""}{etiquetas?.[o] ?? (ETIQUETAS as Record<string, string>)[o]}</button></li>
          ))}
        </ul>
      )}
    </div>
  );
}
