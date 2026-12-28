import { useState, useEffect } from "react";
import { duracion } from "./api";
import * as P from "./player";
import { Cover } from "./ui";
import { Back10, Chapters, Close, Descargando, Down, Fwd30, Heart, InfoIcon, Next, Pause, Play, PipIcon, Prev, Star, Subtitles, Up, Zzz } from "./icons";
import { Estrellas, notaTxt } from "./notas";
import { notify } from "./App";
import { ASA_ICONO, useReordenar } from "./Reordenar";
import { Enlazado, InfoModal, LetraPanel, TranscriptPanel } from "./Info";
import { Modal } from "./ui";
import { abrirMini, hayMini } from "./MiniPip";

const SPEEDS = [0.8, 1, 1.1, 1.2, 1.3, 1.5, 1.75, 2];

export function PlayerBar() {
  const s = P.usePlayer();
  const [open, setOpen] = useState(false);
  const [dormir, setDormir] = useState(false);
  const [propio, setPropio] = useState("");
  const [info, setInfo] = useState(false);
  const [nota, setNota] = useState(false);
  const ro = useReordenar((a, b) => P.moveQueueTo(a, b));
  useEffect(() => {
    const abrir = () => setOpen(true);
    window.addEventListener("mementos-reproductor", abrir);
    return () => window.removeEventListener("mementos-reproductor", abrir);
  }, []);
  // El botón de subtítulos abre el panel del reproductor y baja hasta ellos
  const irASubtitulos = () => {
    setOpen(true);
    setTimeout(() => document.getElementById("np-subtitulos")?.scrollIntoView({ block: "start", behavior: "smooth" }), 60);
  };
  // El botón de capítulos abre el panel y baja hasta la lista
  const irACapitulos = () => {
    setOpen(true);
    setTimeout(() => document.getElementById("np-capitulos")?.scrollIntoView({ block: "start", behavior: "smooth" }), 60);
  };
  if (!s.episode) return null;
  const ch = P.currentChapter(s);
  const img = P.artwork(s);
  const nCap = ch ? s.chapters.indexOf(ch) + 1 : 0;
  const capTxt = ch ? `Capítulo ${nCap}/${s.chapters.length}` : "";
  const dur = s.duration || s.episode.duration_sec;
  const musica = P.esCancion(s.episode);
  const miNota = s.episode.rating ?? 0;
  const valorar = (n: number) => P.ponerNota(n).then((r) => r.aviso && notify(r.aviso), (e) => notify((e as Error).message));
  return (
    <>
      {open && (
        <section className="nowplaying" aria-label="Reproduciendo">
          <button className="icon close" onClick={() => setOpen(false)} title="Cerrar"><Close /></button>
          <div className="np-art"><div className={`np-frame glass${musica ? "" : " al-podcast"}`} title={musica ? undefined : "Ir al pódcast"}
            onClick={musica ? undefined : () => { location.hash = `#/podcast/${s.episode!.podcast_id}`; setOpen(false); }}><Cover src={img} alt={s.episode.title} /><span className="glass-cover-shine" aria-hidden="true" /></div></div>
          <div className="np-info">
            {musica ? <span className="muted">{s.podcastTitle}</span> : <a href={`#/podcast/${s.episode.podcast_id}`} onClick={() => setOpen(false)} className="muted">{s.podcastTitle}</a>}
            <h2>{s.episode.title}</h2>
            {ch && <p className="chapter-now">{capTxt}{ch.title ? ` · ${ch.title}` : ""}</p>}
            <div className="nota-reproductor"><span className="muted small">Tu nota{miNota > 0 ? ` (${notaTxt(miNota)})` : ""}</span><Estrellas valor={miNota} onChange={valorar} size={24} texto={false} /></div>
            {musica ? null : s.chapters.length > 0 ? (
              <ol className="chapters" id="np-capitulos">
                {s.chapters.map((c, i) => (
                  <li key={i} className={c === ch ? "current" : ""}>
                    <button onClick={() => P.seek(c.startMs / 1000)}>
                      <Cover src={c.imageUrl ?? s.episode!.image_url ?? s.podcastImage} alt={c.title} size={44} />
                      <span className="ch-title">{c.title || `Capítulo ${i + 1}`}</span>
                      <span className="muted">{duracion(c.startMs / 1000)}</span>
                    </button>
                  </li>
                ))}
              </ol>
            ) : (
              <p className="muted">{s.episode.has_chapters ? "Cargando capítulos…" : "Este episodio no tiene capítulos."}</p>
            )}
            {!!s.episode.has_transcript && <TranscriptPanel episodioId={s.episode.id} />}
            {musica && P.cancionDe(s.episode.id) && <LetraPanel cancion={P.cancionDe(s.episode.id)!} episodioId={s.episode.id} />}
            {s.episode.description && (
              <>
                <h3>Notas del episodio</h3>
                <p className="desc info-notas"><Enlazado texto={s.episode.description} /></p>
              </>
            )}
            {s.queue.length > s.index + 1 && (
              <>
                <div className="upnext-head">
                  <h3>A continuación</h3>
                  <span className="upnext-btns">
                    {musica && <button className={`glass-btn glass pill${s.shuffle ? " is-on" : ""}`} onClick={P.toggleShuffle} aria-pressed={s.shuffle} title="Al acabar, suena una al azar de las que quedan">Aleatorio: {s.shuffle ? "sí" : "no"}</button>}
                    <button className="glass-btn glass pill" onClick={P.shuffleQueue} title="Mezclar al azar lo que queda">Mezclar</button>
                  </span>
                </div>
                <ul className="upnext glass-list" ref={ro.ref}>
                  {s.queue.slice(s.index + 1).map((e, i, todo) => (
                    <li key={e.id} {...ro.fila(i)}>
                      <span className="asa" role="button" aria-label="Arrastrar para reordenar" title="Arrastra para reordenar" {...ro.asa(i)}>{ASA_ICONO}</span>
                      <button className="upnext-play" onClick={() => P.playQueueAt(i)} title="Reproducir ahora">
                        <Cover src={e.image_url ?? e.podcast_image} alt={e.title} size={36} />
                        <span><strong>{e.title}</strong><span className="muted small">{e.podcast_title}</span></span>
                      </button>
                      <button className="icon" disabled={i === 0} onClick={() => P.moveInQueue(i, -1)} title="Subir"><Up /></button>
                      <button className="icon" disabled={i === todo.length - 1} onClick={() => P.moveInQueue(i, 1)} title="Bajar"><Down /></button>
                      <button className="icon" onClick={() => P.removeFromQueue(i)} title="Quitar de la cola"><Close /></button>
                    </li>
                  ))}
                </ul>
              </>
            )}
          </div>
        </section>
      )}
      <footer className="player glass">
        <button className="player-art" onClick={() => setOpen(!open)} title="Ver capítulos y carátula">
          <Cover src={img} alt={s.episode.title} size={56} />
        </button>
        <div className="player-main">
          <div className="player-titles" onClick={() => setOpen(!open)}>
            <strong>{s.episode.title}</strong>
            <span className="muted">{ch ? `${capTxt} · ` : ""}{ch?.title ? `${ch.title} · ` : ""}{s.podcastTitle}</span>
          </div>
          <div className="player-seek">
            <span className="time">{duracion(s.time)}</span>
            <input type="range" min={0} max={dur || 1} step={1} value={Math.min(s.time, dur || 1)}
              onChange={(e) => P.seek(Number(e.target.value))} aria-label="Posición" />
            <span className="time">-{duracion(Math.max(0, dur - s.time))}</span>
          </div>
          {s.error && <span className="error small">{s.error}</span>}
        </div>
        <div className="player-controls">
          <button className="icon" onClick={s.chapters.length ? P.prevChapter : P.prev} title={s.chapters.length ? "Capítulo anterior" : "Anterior"}><Prev /></button>
          <button className="icon" onClick={() => P.skip(-10)} title="Atrás 10 s"><Back10 /></button>
          <button className="icon play" onClick={P.toggle} title={s.playing ? "Pausa" : "Reproducir"}>
            {s.loading ? <Descargando /> : s.playing ? <Pause size={26} /> : <Play size={26} />}
          </button>
          <button className="icon" onClick={() => P.skip(30)} title="Adelante 30 s"><Fwd30 /></button>
          <button className="icon" onClick={s.chapters.length ? P.nextChapter : P.next} title={s.chapters.length ? "Capítulo siguiente" : "Siguiente episodio"}><Next /></button>
        </div>
        <div className="player-extra">
          <button className={`icon nota-btn${miNota > 0 ? " on" : ""}`} onClick={() => setNota(true)} title={miNota > 0 ? `Tu nota: ${miNota}` : "Valorar"} aria-label="Valorar"><Star on={miNota > 0} size={20} />{miNota > 0 && <span>{miNota}</span>}</button>
          {!musica && <button className={`icon heart ${s.episode.liked ? "on" : ""}`} onClick={P.toggleLike}
            title={s.episode.liked ? "Quitar el corazón" : "Me gusta"} aria-pressed={!!s.episode.liked}><Heart on={!!s.episode.liked} /></button>}
          <select value={s.rate} onChange={(e) => P.setRate(Number(e.target.value))} aria-label="Velocidad">
            {SPEEDS.map((v) => <option key={v} value={v}>{v.toLocaleString("es-ES")}×</option>)}
          </select>
          <button className={`icon sleep ${s.sleepLeft !== null ? "on" : ""}`} onClick={() => setDormir(true)}
            title={s.sleepLeft !== null ? `Se apaga en ${duracion(s.sleepLeft)}` : "Temporizador para dormir"}>
            <Zzz />{s.sleepLeft !== null && <span className="sleep-left">{duracion(s.sleepLeft)}</span>}
          </button>
          {!musica && <button className="icon" onClick={() => setInfo(true)} title="Información del episodio"><InfoIcon /></button>}
          {musica ? <button className="icon cc-on" onClick={irASubtitulos} title="Ir a la letra"><Subtitles /></button> : s.episode.has_transcript
            ? <button className="icon cc-on" onClick={irASubtitulos} title="Ir a los subtítulos"><Subtitles /></button>
            : <button className="icon" disabled title="Este episodio no trae subtítulos"><Subtitles /></button>}
          {hayMini() && <button className="icon" onClick={abrirMini} title="Minirreproductor flotante" aria-label="Minirreproductor flotante"><PipIcon /></button>}
          {s.chapters.length > 0 && <button className="icon" onClick={irACapitulos} title="Ir a los capítulos" aria-label={`Capítulos (${s.chapters.length})`}><span className="cap-n">Cap. {s.chapters.length}</span></button>}
          <button className={`icon ${open ? "on" : ""}`} onClick={() => setOpen(!open)} title="Capítulos y cola"><Chapters /></button>
        </div>
      </footer>
      {nota && (
        <Modal className="sleep-dialog nota-modal" actions={<button className="glass-btn glass pill" onClick={() => setNota(false)}>Cerrar</button>} title={miNota > 0 ? `Tu nota (${notaTxt(miNota)})` : "Tu nota"} onClose={() => setNota(false)}>
          <p className="muted">{s.episode.title}</p>
          <Estrellas valor={miNota} onChange={valorar} size={26} />
        </Modal>
      )}
      {info && <InfoModal podcastId={s.episode.podcast_id} episodioId={s.episode.id} onClose={() => setInfo(false)} />}
      {dormir && (
        <Modal title="Temporizador para dormir" onClose={() => setDormir(false)} className="sleep-dialog" actions={<>
          {s.sleepLeft !== null && <button className="glass-btn glass pill" onClick={() => { P.cancelSleep(); setDormir(false); }}>Quitar el temporizador</button>}
          <button className="glass-btn glass pill" onClick={() => setDormir(false)}>Cerrar</button>
        </>}>
          <p className="muted">Al acabar el tiempo se baja el volumen, se pausa y se apaga el reproductor.</p>
          <div className="sleep-grid">
            {[15, 30, 45, 60, 75, 90, 105, 120, 135].map((m) => (
              <button key={m} className="glass-btn glass pill" onClick={() => { P.setSleep(m); setDormir(false); }}>
                {m < 60 ? `${m} min` : m % 60 === 0 ? `${m / 60} h` : `${Math.floor(m / 60)} h ${m % 60}`}
              </button>
            ))}
          </div>
          <form className="sleep-custom" onSubmit={(e) => {
            e.preventDefault();
            const m = Number(propio);
            if (m >= 1 && m <= 720) { P.setSleep(m); setPropio(""); setDormir(false); }
          }}>
            <input type="number" min={1} max={720} inputMode="numeric" placeholder="Otro tiempo (minutos)" value={propio} onChange={(e) => setPropio(e.target.value)} aria-label="Minutos" />
            <button className="primary pill-strong" disabled={!(Number(propio) >= 1 && Number(propio) <= 720)}>Apagar</button>
          </form>
        </Modal>
      )}
    </>
  );
}
