import { useEffect, useState } from "react";
import { api, duracion, duracionLarga, fecha, type Episode, type Lista, type PodcastDetail } from "../api";
import { notify } from "../App";
import { Cover, Modal } from "../ui";
import { onProgressSaved, play, toggle, usePlayer } from "../player";
import { Chapters, Check, DoneAll, Pause, Play, Refresh, Sparkle } from "../icons";
import { refreshCounters } from "../counters";

export function PodcastPage({ id }: { id: number }) {
  const [p, setP] = useState<PodcastDetail | null>(null);
  const [eps, setEps] = useState<Episode[] | null>(null);
  const [hidePlayed, setHidePlayed] = useState(localStorage.getItem("ocultarEscuchados") === "1");
  const [openId, setOpenId] = useState<number | null>(null);
  const [listas, setListas] = useState<Lista[] | null>(null);
  const [sel, setSel] = useState<number[]>([]);
  const [busy, setBusy] = useState(false);
  const player = usePlayer();

  const load = () => {
    api.podcast(id).then(setP, (e) => notify(e.message));
    api.episodios(id).then(setEps, () => {});
    refreshCounters();
  };
  useEffect(load, [id]);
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
    if (!confirm(`¿Quitar «${p.title}» y su progreso?`)) return;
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
    if (!confirm(`¿Marcar todos los episodios de «${p.title}» como escuchados? También salen de Novedades.`)) return;
    await api.todoEscuchado(id);
    load();
    notify("Todo marcado como escuchado");
  };
  const toggleNews = async (on: boolean) => {
    await api.enNovedades(id, on);
    setP({ ...p, in_news: on ? 1 : 0 });
    load();
  };

  const shown = (eps ?? []).filter((e) => !hidePlayed || !e.played || e.id === player.episode?.id);
  return (
    <div>
      <header className="podcast-head">
        <Cover src={p.image_url} alt={p.title} size={160} />
        <div>
          <h1>{p.title}</h1>
          {p.author && <p className="muted">{p.author}</p>}
          {p.last_error && <p className="error small">Última actualización fallida: {p.last_error}</p>}
          {p.description && <p className="desc clamp">{p.description}</p>}
          <div className="row">
            <button onClick={refresh} disabled={busy}><Refresh /> {busy ? "Actualizando…" : "Actualizar"}</button>
            <button onClick={allPlayed}><DoneAll /> Marcar todo como escuchado</button>
            <button onClick={openLists}>Listas…</button>
            <button className="danger" onClick={remove}>Quitar podcast</button>
            <label className="check"><input type="checkbox" checked={hidePlayed}
              onChange={(e) => { setHidePlayed(e.target.checked); localStorage.setItem("ocultarEscuchados", e.target.checked ? "1" : "0"); }} />
              Ocultar escuchados</label>
            <label className="check" title="Los episodios que vayan llegando de este podcast aparecen en Novedades">
              <input type="checkbox" checked={!!p.in_news} onChange={(e) => toggleNews(e.target.checked)} />
              Añadir a Novedades</label>
          </div>
        </div>
      </header>

      {eps === null ? <p className="muted">Cargando episodios…</p> : (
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
                    {fecha(e.pub_date)}{e.duration_sec ? ` · ${duracionLarga(e.duration_sec)}` : ""}
                    {e.is_new ? <span className="tag new" title="En Novedades"><Sparkle /> nuevo</span> : null}
                    {e.has_chapters ? <span className="tag" title="Tiene capítulos"><Chapters /> capítulos</span> : null}
                    {e.played ? " · Escuchado" : pos > 0 && e.duration_sec ? ` · Quedan ${duracion(e.duration_sec - pos)}` : ""}
                  </div>
                  {!e.played && pos > 0 && e.duration_sec > 0 && <progress max={e.duration_sec} value={pos} />}
                  {openId === e.id && e.description && <p className="desc">{e.description}</p>}
                </div>
                <div className="ep-actions">
                  <button className="icon play-sm" title={current && player.playing ? "Pausa" : "Reproducir"}
                    onClick={() => (current ? toggle() : play(e, eps, p.title, p.image_url))}>
                    {current && player.playing ? <Pause size={18} /> : <Play size={18} />}
                  </button>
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
