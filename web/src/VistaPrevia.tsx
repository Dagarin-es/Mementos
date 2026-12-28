// Vista previa de un episodio: se ve la ficha (carátula, notas, capítulos) sin reproducir nada ni tocar lo que suena.
import { useEffect, useState, useSyncExternalStore } from "react";
import { api, duracion, duracionLarga, type Chapter, type Episode } from "./api";
import * as P from "./player";
import { Cover, Modal } from "./ui";
import { Enlazado, InfoModal } from "./Info";
import { Heart, InfoIcon, Play, QueueNext } from "./icons";
import { notify } from "./App";

interface Abierta { ep: Episode; lista: Episode[]; nov: boolean }
let abierta: Abierta | null = null;
const oyentes = new Set<() => void>();
const poner = (a: Abierta | null) => { abierta = a; oyentes.forEach((f) => f()); };
/** Abre la vista previa de `ep`; `lista` es la lista de donde viene (Novedades, Corazones) para seguir con ella al darle a Reproducir. */
export function abrirVistaPrevia(ep: Episode, lista: Episode[] = [], nov = false) {
  // Si es el que suena, no hay vista previa: se abre el reproductor de siempre
  if (P.estadoActual().episode?.id === ep.id) { document.querySelector<HTMLButtonElement>(".player-art")?.click(); return; }
  poner({ ep, lista, nov });
}

export function VistaPreviaHost() {
  const a = useSyncExternalStore((l) => (oyentes.add(l), () => oyentes.delete(l)), () => abierta);
  if (!a) return null;
  return <Vista key={a.ep.id} a={a} onClose={() => poner(null)} />;
}

function Vista({ a, onClose }: { a: Abierta; onClose: () => void }) {
  const { ep } = a;
  const [caps, setCaps] = useState<Chapter[]>([]);
  const [info, setInfo] = useState(false);
  const [liked, setLiked] = useState(!!ep.liked);
  useEffect(() => { if (ep.has_chapters) api.capitulos(ep.id).then(setCaps, () => {}); }, [ep.id]);
  const reproducir = (desde?: number) => { P.playKeeping(ep, a.lista, desde); onClose(); };
  const corazon = async () => { try { await api.corazon(ep.id, !liked); setLiked(!liked); } catch (e) { notify((e as Error).message); } };
  return (
    <Modal title={ep.title} onClose={onClose} className="diario-modal" cabecera={
      <button className={`glass-btn glass corazon${liked ? " is-on" : ""}`} onClick={corazon} aria-pressed={liked} title="Me gusta" aria-label="Me gusta"><Heart on={liked} /></button>
    } actions={<button onClick={onClose}>Cerrar</button>}>
      <div className="ficha-cab">
        <div className="ficha-izq"><a href={`#/podcast/${ep.podcast_id}`} onClick={onClose} title="Ir al pódcast"><Cover src={ep.image_url ?? ep.podcast_image ?? null} alt={ep.title} size={140} /></a></div>
        <div>
          <p className="muted small">{[ep.podcast_title, ep.duration_sec ? duracionLarga(ep.duration_sec) : null].filter(Boolean).join(" · ")}</p>
          <div className="row-actions">
            <button className="primary pill-strong" onClick={() => reproducir()}><Play size={16} /> Reproducir</button>
            <button className="glass-btn glass pill" onClick={() => { P.playNext(ep, ep.podcast_title, ep.podcast_image); notify("Suena a continuación"); }}><QueueNext /> A continuación</button>
            <button className="glass-btn glass pill" onClick={() => { P.addToQueue(ep, ep.podcast_title, ep.podcast_image); notify("Añadido a En cola"); }}>A la cola</button>
            <button className="glass-btn glass pill" onClick={() => setInfo(true)}><InfoIcon /> Info</button>
          </div>
        </div>
      </div>
      {ep.description && (<><h3>Notas del episodio</h3><p className="desc info-notas"><Enlazado texto={ep.description} /></p></>)}
      {caps.length > 0 && (
        <>
          <h3>Capítulos</h3>
          <ol className="chapters">
            {caps.map((c, i) => (
              <li key={i}>
                <button onClick={() => reproducir(c.startMs / 1000)}>
                  <Cover src={c.imageUrl ?? ep.image_url ?? ep.podcast_image ?? null} alt={c.title} size={44} />
                  <span className="ch-title">{c.title || `Capítulo ${i + 1}`}</span>
                  <span className="muted">{duracion(c.startMs / 1000)}</span>
                </button>
              </li>
            ))}
          </ol>
        </>
      )}
      {info && <InfoModal podcastId={ep.podcast_id} episodioId={ep.id} onClose={() => setInfo(false)} />}
    </Modal>
  );
}
