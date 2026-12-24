import { Enlazado } from "../Info";
import { Estrellas, NotaChip, notaTxt } from "../notas";
import { useEffect, useState } from "react";
import { api, duracion, duracionLarga, fecha, type Chapter, type Episode, type Lista, type PodcastDetail } from "../api";
import { notify } from "../App";
import { CcBadge, confirmar, Cover, GlassCover, Modal } from "../ui";
import { addToQueue, onProgressSaved, play, playKeeping, playNext, seek, toggle, usePlayer } from "../player";
import { InfoModal } from "../Info";
import { Back, Chapters, Check, ChevronDown, DoneAll, EyeOff, Grid, InfoIcon, ListPlus, Pause, Play, QueueNext, Refresh, Rows, Sparkle, Trash } from "../icons";
import { refreshCounters } from "../counters";

export function PodcastPage({ id }: { id: number }) {
  const [p, setP] = useState<PodcastDetail | null>(null);
  const [eps, setEps] = useState<Episode[] | null>(null);
  const [hidePlayed, setHidePlayed] = useState(localStorage.getItem("ocultarEscuchados") === "1");
  const [openId, setOpenId] = useState<number | null>(null);
  const [listas, setListas] = useState<Lista[] | null>(null);
  const [sel, setSel] = useState<number[]>([]);
  const [busy, setBusy] = useState(false);
  const [info, setInfo] = useState<{ ep?: number } | null>(null);
  const [caps, setCaps] = useState<{ id: number; list: Chapter[] | null } | null>(null);
  const [mosaico, setMosaico] = useState(localStorage.getItem("episodiosEnMosaico") === "1");
  const player = usePlayer();

  const load = () => {
    api.podcast(id).then(setP, (e) => notify(e.message));
    api.episodios(id).then(setEps, () => {});
    refreshCounters();
  };
  useEffect(load, [id]);
  useEffect(() => { window.scrollTo(0, 0); }, [id]);
  useEffect(() => onProgressSaved(() => api.episodios(id).then(setEps, () => {})), [id]);

  if (!p) return <p className="muted">Cargando…</p>;

  const refresh = async () => {
    setBusy(true);
    try {
      await api.refrescar(id);
      load();
      notify("Actualizado");
    } catch (e) {
      notify((e as Error).message);
    } finally {
      setBusy(false);
    }
  };
  const remove = async () => {
    if (!(await confirmar({ titulo: `¿Quitar «${p.title}»?`, texto: "Se borran también sus episodios y lo que llevas escuchado.", aceptar: "Quitar podcast", peligro: true }))) return;
    await api.quitar(id);
    location.hash = "#/";
  };
  const openLists = async () => {
    setListas(await api.listas());
    setSel(p.listas);
  };
  const saveLists = async () => {
    await api.listasDePodcast(id, sel);
    setListas(null);
    load();
  };
  const togglePlayed = async (e: Episode) => {
    await api.progreso(e.id, 0, !e.played);
    setEps((all) => all?.map((x) => (x.id === e.id ? { ...x, played: e.played ? 0 : 1, position_ms: 0, is_new: 0 } : x)) ?? null);
    refreshCounters();
  };
  const allPlayed = async () => {
    if (!(await confirmar({ titulo: "¿Marcar todo como escuchado?", texto: `Todos los episodios de «${p.title}» quedan como escuchados y salen de Novedades.`, aceptar: "Marcar" }))) return;
    await api.todoEscuchado(id);
    load();
    notify("Todo marcado como escuchado");
  };
  const toggleNews = async (on: boolean) => {
    await api.enNovedades(id, on);
    setP({ ...p, in_news: on ? 1 : 0 });
    load();
  };

  const toggleHide = () => {
    setHidePlayed(!hidePlayed);
    localStorage.setItem("ocultarEscuchados", hidePlayed ? "0" : "1");
  };
  const showChapters = (e: Episode) => {
    if (caps?.id === e.id) return setCaps(null);
    setCaps({ id: e.id, list: null });
    api.capitulos(e.id).then((list) => setCaps((c) => (c?.id === e.id ? { id: e.id, list } : c)), () => setCaps({ id: e.id, list: [] }));
  };
  const playChapter = async (e: Episode, c: Chapter) => {
    if (player.episode?.id !== e.id) play(e, eps ?? [], p.title, p.image_url, c.startMs / 1000);
    else seek(c.startMs / 1000);
  };

  const cambiarVista = () => {
    localStorage.setItem("episodiosEnMosaico", mosaico ? "0" : "1");
    setMosaico(!mosaico);
  };

  const shown = (eps ?? []).filter((e) => !hidePlayed || !e.played || e.id === player.episode?.id);
  return (
    <div>
      <div className="page-nav">
        <button className="glass-btn glass" onClick={volver} title="Volver" aria-label="Volver"><Back /></button>
        <button className="glass-btn glass" onClick={cambiarVista} title={mosaico ? "Episodios en lista" : "Episodios en mosaico"}
          aria-label={mosaico ? "Episodios en lista" : "Episodios en mosaico"}>{mosaico ? <Rows /> : <Grid />}</button>
      </div>
      <header className="podcast-head">
        <div className="podcast-ambient" style={p.image_url ? { backgroundImage: `url("${p.image_url}")` } : undefined} aria-hidden="true" />
        <GlassCover src={p.image_url} alt={p.title} size={168} />
        <div className="podcast-info">
          <h1>{p.title}</h1>
          {p.author && <p className="muted">{p.author}</p>}
          {!!p.valorados && <p className="small"><Estrellas valor={p.nota_media ?? 0} size={16} texto={false} /> <b>{notaTxt(p.nota_media ?? 0)}</b> <span className="muted">de media · {p.valorados === 1 ? "1 episodio valorado" : `${p.valorados} episodios valorados`}</span></p>}
          {p.last_error && <p className="error small">Última actualización fallida: {p.last_error}</p>}
          {p.description && <p className="desc clamp info-notas"><Enlazado texto={p.description} /></p>}
          <div className="podcast-bar">
            <nav className="action-pill glass" aria-label="Acciones del podcast">
              <button className="act" onClick={refresh} disabled={busy}><Refresh /><span>{busy ? "Actualizando…" : "Actualizar"}</span></button>
              <button className="act" onClick={allPlayed} title="Marcar todo como escuchado"><DoneAll /><span>Todo escuchado</span></button>
              <button className="act" onClick={openLists}><ListPlus /><span>Listas</span></button>
              <button className="act" onClick={() => setInfo({})} title="Información y Tags 2.0"><InfoIcon /><span>Info</span></button>
              <button className="act act-danger" onClick={remove}><Trash /><span>Quitar</span></button>
            </nav>
            <nav className="action-pill glass" aria-label="Opciones del podcast">
              <button className={`act toggle${hidePlayed ? " is-on" : ""}`} aria-pressed={hidePlayed} onClick={toggleHide}
                title="No mostrar los episodios ya escuchados"><EyeOff /><span>Ocultar escuchados</span><i className="dot" /></button>
              <button className={`act toggle${p.in_news ? " is-on" : ""}`} aria-pressed={!!p.in_news} onClick={() => toggleNews(!p.in_news)}
                title="Los episodios que vayan llegando de este podcast aparecen en Novedades"><Sparkle /><span>En Novedades</span><i className="dot" /></button>
            </nav>
          </div>
        </div>
      </header>

      {eps === null ? <p className="muted">Cargando episodios…</p> : mosaico ? (
        <div className="grid episode-grid">
          {shown.map((e) => {
            const current = player.episode?.id === e.id;
            return (
              <div key={e.id} className={`tile ep-tile${e.played ? " played" : ""}${current ? " current" : ""}`}>
                <button className="glass-art" onClick={() => (current ? toggle() : playKeeping({ ...e, podcast_title: p.title, podcast_image: p.image_url }, []))}
                  title={current && player.playing ? "Pausa" : `Escuchar: ${e.title}`}>
                  <Cover src={e.image_url ?? p.image_url} alt={e.title} />
                  <span className="ep-tile-play">{current && player.playing ? <Pause size={18} /> : <Play size={18} />}</span>
                </button>
                {e.is_new ? <span className="badge left" title="En Novedades">nuevo</span> : null}
                <span className="tile-title">{e.title}</span>
                <span className="muted small ep-tile-meta">
                  <span>{fecha(e.pub_date)}{e.duration_sec ? ` · ${duracionLarga(e.duration_sec)}` : ""}{!!e.has_transcript && <> <CcBadge /></>}{e.played ? (e.listened_at ? ` · Escuchado el ${fecha(e.listened_at)}` : " · Escuchado") : ""}</span>
                  <button className="icon mini" title="Reproducir a continuación" onClick={() => playNext(e, p.title, p.image_url)}><QueueNext /></button>
                  <button className="icon mini" title="Información" onClick={() => setInfo({ ep: e.id })}><InfoIcon /></button>
                  <button className={`icon mini ${e.played ? "on" : ""}`} title={e.played ? "Marcar como no escuchado" : "Marcar como escuchado"}
                    onClick={() => togglePlayed(e)}><Check /></button>
                </span>
              </div>
            );
          })}
          {shown.length === 0 && <p className="empty">No hay episodios que mostrar.</p>}
        </div>
      ) : (
        <ul className="episodes">
          {shown.map((e) => {
            const current = player.episode?.id === e.id;
            const pos = current ? player.time : e.position_ms / 1000;
            return (
              <li key={e.id} className={`${e.played ? "played" : ""} ${current ? "current" : ""}`}>
                <Cover src={e.image_url ?? p.image_url} alt={e.title} size={72} />
                <div className="ep-main">
                  <button className="ep-title" onClick={() => setOpenId(openId === e.id ? null : e.id)}>{e.title}</button>
                  <div className="muted small">
                    {fecha(e.pub_date)}{e.duration_sec ? ` · ${duracionLarga(e.duration_sec)}` : ""}{!!e.has_transcript && <> <CcBadge /></>}
                    <NotaChip valor={e.rating} />
                    {e.is_new ? <span className="tag new" title="En Novedades"><Sparkle /> nuevo</span> : null}
                    {e.has_chapters ? (
                      <button className={`tag tag-btn${caps?.id === e.id ? " is-open" : ""}`} aria-expanded={caps?.id === e.id}
                        onClick={() => showChapters(e)} title="Ver los capítulos"><Chapters /> capítulos <ChevronDown /></button>
                    ) : null}
                    {e.played ? (e.listened_at ? ` · Escuchado el ${fecha(e.listened_at)}` : " · Escuchado") : pos > 0 && e.duration_sec ? ` · Quedan ${duracion(e.duration_sec - pos)}` : ""}
                  </div>
                  {!e.played && pos > 0 && e.duration_sec > 0 && <progress max={e.duration_sec} value={pos} />}
                  {openId === e.id && e.description && <p className="desc info-notas"><Enlazado texto={e.description} /></p>}
                  {caps?.id === e.id && (
                    caps.list === null ? <p className="muted small">Cargando capítulos…</p>
                    : caps.list.length === 0 ? <p className="muted small">No se han podido leer los capítulos.</p>
                    : (
                      <ol className="ep-chapters">
                        {caps.list.map((c, i) => (
                          <li key={i}>
                            <button onClick={() => playChapter(e, c)} title="Escuchar desde aquí">
                              <Cover src={c.imageUrl ?? e.image_url ?? p.image_url} alt={c.title} size={40} />
                              <span className="ep-chapter-title">{c.title}</span>
                              <span className="time">{duracion(c.startMs / 1000)}</span>
                            </button>
                          </li>
                        ))}
                      </ol>
                    )
                  )}
                </div>
                <div className="ep-actions">
                  <button className="icon play-sm" title={current && player.playing ? "Pausa" : "Reproducir"}
                    onClick={() => (current ? toggle() : playKeeping({ ...e, podcast_title: p.title, podcast_image: p.image_url }, []))}>
                    {current && player.playing ? <Pause size={18} /> : <Play size={18} />}
                  </button>
                  <button className="icon" title="Reproducir a continuación (Mayús: al final de la cola)" onClick={(ev) => { ev.shiftKey ? addToQueue(e, p.title, p.image_url) : playNext(e, p.title, p.image_url); notify("Añadido a la cola"); }}><QueueNext /></button>
                  <button className="icon" title="Información" onClick={() => setInfo({ ep: e.id })}><InfoIcon /></button>
                  <button className={`icon ${e.played ? "on" : ""}`} title={e.played ? "Marcar como no escuchado" : "Marcar como escuchado"} onClick={() => togglePlayed(e)}>
                    <Check />
                  </button>
                </div>
              </li>
            );
          })}
          {shown.length === 0 && <p className="empty">No hay episodios que mostrar.</p>}
        </ul>
      )}

      {info && <InfoModal podcastId={id} episodioId={info.ep} onClose={() => setInfo(null)} />}
      {listas && (
        <Modal title="Listas de este podcast" onClose={() => setListas(null)} actions={<>
          <button onClick={() => setListas(null)}>Cancelar</button>
          <button className="primary" onClick={saveLists}>Guardar</button>
        </>}>
          {listas.length === 0 ? <p className="muted">Aún no hay listas. Créalas en la pestaña Listas.</p> : listas.map((l) => (
            <label key={l.id} className="check block">
              <input type="checkbox" checked={sel.includes(l.id)}
                onChange={(ev) => setSel(ev.target.checked ? [...sel, l.id] : sel.filter((x) => x !== l.id))} />
              {l.name}
            </label>
          ))}
        </Modal>
      )}
    </div>
  );
}

// ¿Se ha navegado dentro de la web? (si se abrió el enlace del podcast directamente, «Volver» lleva a Podcasts)
let navegado = false;
window.addEventListener("hashchange", () => { navegado = true; });

/** Vuelve a donde estabas (la lista de podcasts, Novedades…); si entraste directo, a Podcasts. */
function volver() {
  if (navegado) history.back();
  else location.hash = "#/";
}
