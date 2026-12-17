import { useEffect, useRef, type ReactNode } from "react";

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
export function Modal({ title, onClose, children, actions }: { title: string; onClose: () => void; children: ReactNode; actions?: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const d = ref.current!;
    d.showModal();
    return () => d.close();
  }, []);
  return (
    <dialog ref={ref} className="modal" onCancel={(e) => { e.preventDefault(); onClose(); }}>
      <h2>{title}</h2>
      <div className="modal-body">{children}</div>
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
