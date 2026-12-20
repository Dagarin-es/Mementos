import { NotaChip } from "../notas";
import { useEffect, useState } from "react";
import { api, duracionLarga, fecha, type Episode } from "../api";
import { notify } from "../App";
import { CcBadge, Cover } from "../ui";
import { addToQueue, onProgressSaved, playKeeping, playNext, toggle, usePlayer } from "../player";
import { InfoModal } from "../Info";
import { abrirVistaPrevia } from "../VistaPrevia";
import { Heart, InfoIcon, Pause, Play, QueueNext } from "../icons";

/** Corazones: los episodios que te han gustado. Lo que empieces aquí sigue con el resto de la lista. */
export function HeartsPage() {
  const [eps, setEps] = useState<Episode[] | null>(null);
  const [info, setInfo] = useState<Episode | null>(null);
  const player = usePlayer();
  const load = () => api.corazones().then(setEps, (e) => notify(e.message));
  useEffect(() => { load(); return onProgressSaved(load); }, []);

  const quitar = async (e: Episode) => {
    setEps((all) => all?.filter((x) => x.id !== e.id) ?? null);
    await api.corazon(e.id, false).catch(() => {});
    if (player.episode?.id === e.id) load();
  };

  return (
    <div>
      {eps === null ? <p className="muted">Cargando…</p> : eps.length === 0 ? (
        <div className="empty card">
          <p><strong>Aún no hay ninguno.</strong></p>
          <p className="muted">Pulsa el corazón del reproductor (o el de Android Auto) en un episodio que te guste y saldrá aquí.</p>
        </div>
      ) : (
        <ul className="episodes card-list">
          {eps.map((e) => {
            const current = player.episode?.id === e.id;
            return (
              <li key={e.id} className={current ? "current" : ""}>
                <Cover src={e.image_url ?? e.podcast_image} alt={e.title} size={72} />
                <div className="ep-main">
                  <a href={`#/podcast/${e.podcast_id}`} className="muted small ep-podcast">{e.podcast_title}</a>
                  <button className="link ep-title-text" onClick={() => (current ? toggle() : abrirVistaPrevia(e, eps))} title="Ver el episodio sin reproducirlo"><strong>{e.title}</strong></button>
                  <div className="muted small">{fecha(e.pub_date)}{e.duration_sec ? ` · ${duracionLarga(e.duration_sec)}` : ""}{!!e.has_transcript && <> <CcBadge /></>}<NotaChip valor={e.rating} />
                    {e.played ? (e.listened_at ? ` · Escuchado el ${fecha(e.listened_at)}` : " · Escuchado") : ""}</div>
                </div>
                <div className="ep-actions">
                  <button className="icon play-sm" title={current && player.playing ? "Pausa" : "Reproducir"}
                    onClick={() => (current ? toggle() : playKeeping(e, eps))}>
                    {current && player.playing ? <Pause size={18} /> : <Play size={18} />}
                  </button>
                  <button className="icon" title="Reproducir a continuación (Mayús: al final de la cola)" onClick={(ev) => { ev.shiftKey ? addToQueue(e) : playNext(e); notify("Añadido a la cola"); }}><QueueNext /></button>
                  <button className="icon" title="Información" onClick={() => setInfo(e)}><InfoIcon /></button>
                  <button className="icon heart on" title="Quitar el corazón" onClick={() => quitar(e)}><Heart on /></button>
                </div>
              </li>
            );
          })}
        </ul>
      )}
      {info && <InfoModal podcastId={info.podcast_id} episodioId={info.id} onClose={() => setInfo(null)} />}
    </div>
  );
}
