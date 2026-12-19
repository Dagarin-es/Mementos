import { useEffect, useState } from "react";
import { createPortal } from "react-dom";
import { duracion } from "./api";
import * as P from "./player";
import { Cover } from "./ui";
import { Close, Next, Pause, Play, Prev } from "./icons";

interface DocPip { requestWindow(o?: { width?: number; height?: number }): Promise<Window>; window: Window | null }
const dpip = (): DocPip | undefined => (window as unknown as { documentPictureInPicture?: DocPip }).documentPictureInPicture;

/** ¿Este navegador sabe sacar una ventana flotante propia? (Chrome y Edge de escritorio) */
export const hayMini = () => !!dpip();
export const abrirMini = () => window.dispatchEvent(new Event("mementos:mini"));

/** Minirreproductor: una ventana flotante (Picture-in-Picture) con carátula, título, progreso y controles. */
export function MiniHost() {
  const [win, setWin] = useState<Window | null>(null);
  useEffect(() => {
    const abrir = async () => {
      const d = dpip();
      if (!d) return;
      if (d.window) { d.window.focus(); return; }
      const w = await d.requestWindow({ width: 380, height: 150 }).catch(() => null);
      if (!w) return;
      // Mismos estilos y tema que la web
      for (const n of Array.from(document.querySelectorAll('link[rel="stylesheet"], style'))) w.document.head.appendChild(n.cloneNode(true));
      w.document.documentElement.className = document.documentElement.className;
      w.document.title = "Mementos";
      w.document.body.className = "mini-body";
      w.addEventListener("pagehide", () => setWin(null));
      setWin(w);
    };
    window.addEventListener("mementos:mini", abrir);
    return () => window.removeEventListener("mementos:mini", abrir);
  }, []);
  // El tema puede cambiar con la ventana abierta
  useEffect(() => {
    if (!win) return;
    const o = new MutationObserver(() => { win.document.documentElement.className = document.documentElement.className; });
    o.observe(document.documentElement, { attributes: true, attributeFilter: ["class"] });
    return () => o.disconnect();
  }, [win]);
  return win ? createPortal(<Mini />, win.document.body) : null;
}

/**
 * Se adapta al tamaño de la ventana con consultas de contenedor (ver `.mini-body` en styles.css): al agrandarla enseña lo que viene
 * a continuación; al reducirla, la carátula, los textos y los botones se encogen y, por debajo de un mínimo, se ocultan los tiempos.
 */
function Mini() {
  const s = P.usePlayer();
  if (!s.episode) return <p className="mini-vacio muted">No suena nada.</p>;
  const ch = P.currentChapter(s);
  const dur = s.duration || s.episode.duration_sec;
  const musica = P.esCancion(s.episode);
  const resto = s.queue.slice(s.index + 1, s.index + 1 + 30);
  return (
    <div className="mini">
      <div className="mini-top">
        <Cover src={P.artwork(s)} alt="" />
        <div className="mini-main">
          <strong className="mini-titulo">{s.episode.title}</strong>
          <span className="muted small mini-sub">{ch?.title ? `${ch.title} · ` : ""}{s.podcastTitle}</span>
          <input type="range" className="mini-barra" min={0} max={dur || 1} step={1} value={Math.min(s.time, dur || 1)}
            onChange={(e) => P.seek(Number(e.target.value))} aria-label="Posición" />
          <div className="mini-fila">
            <span className="muted small mini-tiempo">{duracion(s.time)}</span>
            <span className="mini-botones">
              <button className="icon" onClick={musica || !s.chapters.length ? P.prev : P.prevChapter} title="Anterior"><Prev /></button>
              <button className="icon play-sm" onClick={P.toggle} title={s.playing ? "Pausa" : "Reproducir"}>{s.playing ? <Pause /> : <Play />}</button>
              <button className="icon" onClick={musica || !s.chapters.length ? P.next : P.nextChapter} title="Siguiente"><Next /></button>
            </span>
            <span className="muted small mini-tiempo">-{duracion(Math.max(0, dur - s.time))}</span>
          </div>
        </div>
      </div>
      <div className="mini-cola">
        <h3>{resto.length ? `A continuación · ${s.queue.length - s.index - 1}` : "No hay nada a continuación"}</h3>
        <ul>
          {resto.map((e, i) => (
            <li key={e.id}>
              <button className="mini-cola-play" onClick={() => P.playQueueAt(i)} title="Reproducir ahora">
                <Cover src={e.image_url ?? e.podcast_image} alt="" size={32} />
                <span><strong>{e.title}</strong><span className="muted small">{e.podcast_title}</span></span>
              </button>
              <button className="icon" onClick={() => P.removeFromQueue(i)} title="Quitar de la cola" aria-label="Quitar de la cola"><Close /></button>
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}
