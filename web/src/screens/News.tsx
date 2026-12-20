import { CabAcciones } from "../cabecera";
import { NotaChip } from "../notas";
import { useEffect, useMemo, useState } from "react";
import { api, duracion, duracionLarga, fecha, type Episode, type Lista } from "../api";
import { notify } from "../App";
import { CcBadge, confirmar, Cover, SortMenu } from "../ui";
import { fusionar, guardarManual, leerGuardado, leerManual, ordenarNovedades, ORDENES_NOVEDADES, useArrastrar, type Orden } from "../orden";
import { addToQueue, onProgressSaved, playNext, toggle, usePlayer } from "../player";
import { InfoModal } from "../Info";
import { abrirVistaPrevia } from "../VistaPrevia";
import * as P from "../player";
import { refreshCounters, useCounters } from "../counters";
import { Check, Close, DoneAll, Grip, InfoIcon, Pause, Play, QueueNext, Refresh } from "../icons";

/** Novedades: los episodios nuevos de los podcasts que sigues (los que tienen «Añadir a Novedades»). */
export function NewsPage() {
  const [listas, setListas] = useState<Lista[]>([]);
  const [lista, setLista] = useState<number>(Number(localStorage.getItem("listaNovedades") ?? 0));
  const [eps, setEps] = useState<Episode[] | null>(null);
  const [busy, setBusy] = useState(false);
  const [info, setInfo] = useState<Episode | null>(null);
  const counters = useCounters();
  const player = usePlayer();
  const [orden, setOrden] = useState<Orden>(() => leerGuardado("ordenNovedades", ORDENES_NOVEDADES, "nuevo"));
  const [manual, setManual] = useState<number[]>(leerManual);
  const elegirOrden = (o: Orden) => { localStorage.setItem("ordenNovedades", o); setOrden(o); };
  const ordenados = useMemo(() => (eps ? ordenarNovedades(eps, orden, manual) : null), [eps, orden, manual]);
  const arrastre = useArrastrar(ordenados ?? [], (ids) => {
    const m = fusionar(manual, ids);
    guardarManual(m); setManual(m); elegirOrden("manual");
  });

  const load = () => {
    api.novedades(lista || undefined).then((l) => { setEps(l); if (!lista) P.sincronizarNovedades(l); }, (e) => notify(e.message));
    refreshCounters();
  };
  useEffect(() => { api.listas().then(setListas, () => {}); }, []);
  useEffect(() => {
    localStorage.setItem("listaNovedades", String(lista));
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [lista]);
  useEffect(() => onProgressSaved(() => api.novedades(lista || undefined).then(setEps, () => {})), [lista]);

  const refreshAll = async () => {
    setBusy(true);
    try {
      const r = await api.refrescarTodo();
      notify(r.fallidos.length ? `${r.fallidos.length} feeds no se pudieron actualizar` : "Todo al día");
      load();
    } catch (e) {
      notify((e as Error).message);
    } finally {
      setBusy(false);
    }
  };
  const dismiss = async (e: Episode) => {
    setEps((all) => all?.filter((x) => x.id !== e.id) ?? null);
    await api.quitarNovedad(e.id).catch(() => {});
    refreshCounters();
  };
  const markPlayed = async (e: Episode) => {
    setEps((all) => all?.filter((x) => x.id !== e.id) ?? null);
    await api.progreso(e.id, 0, true).catch(() => {});
    refreshCounters();
  };
  const clearAll = async () => {
    const n = eps?.length ?? 0;
    if (!n || !(await confirmar({ titulo: `¿Quitar ${n === 1 ? "el episodio" : `los ${n} episodios`} de Novedades?`, texto: "No se marcan como escuchados.", aceptar: "Quitar" }))) return;
    await api.vaciarNovedades(lista || undefined);
    load();
  };
  // La cola son las Novedades tal como las ves (orden y lista elegidos)
  const playEpisode = (e: Episode) => { P.marcarAutoNovedades(arrastre.items.map((x) => x.id)); P.playKeeping(e, arrastre.items); };

  return (
    <div>
      <CabAcciones>
        <button className={`glass-btn glass${busy ? " girando" : ""}`} onClick={refreshAll} disabled={busy} title="Buscar episodios nuevos" aria-label="Buscar episodios nuevos"><Refresh /></button>
        {!!eps?.length && <button className="glass-btn glass pill" onClick={clearAll}><DoneAll /> Vaciar</button>}
      </CabAcciones>
      <div className="row" style={{ marginBottom: ".4rem" }}><SortMenu opciones={ORDENES_NOVEDADES} valor={orden} onPick={elegirOrden} /></div>
      {(
        <div className="chips">
          <button className={lista === 0 ? "chip on" : "chip"} onClick={() => setLista(0)}>
            Todas{counters.novedades ? <span className="count">{counters.novedades}</span> : null}
          </button>
          {listas.map((l) => (
            <button key={l.id} className={lista === l.id ? "chip on" : "chip"} onClick={() => setLista(l.id)}>
              {l.name}{counters.listas[l.id] ? <span className="count">{counters.listas[l.id]}</span> : null}
            </button>
          ))}
        </div>
      )}
      {eps === null ? <p className="muted">Cargando…</p> : eps.length === 0 ? (
        <div className="empty card">
          <p><strong>No hay nada nuevo.</strong></p>
          <p className="muted">Aquí aparecen los episodios que van llegando de los podcasts que sigues. Salen al escucharlos,
            al marcarlos como escuchados o al quitarlos. En cada podcast puedes decidir si entra en Novedades.</p>
        </div>
      ) : (
        <ul className="episodes card-list">
          {arrastre.items.map((e) => {
            const current = player.episode?.id === e.id;
            const pos = current ? player.time : e.position_ms / 1000;
            return (
              <li key={e.id} data-id={e.id} className={`${current ? "current" : ""}${arrastre.activo === e.id ? " dragging" : ""}`}>
                <span className="grip" title="Arrastrar para cambiar el orden" aria-label="Arrastrar para cambiar el orden" {...arrastre.asa(e.id)}><Grip /></span>
                <Cover src={e.image_url ?? e.podcast_image} alt={e.title} size={72} />
                <div className="ep-main">
                  <a href={`#/podcast/${e.podcast_id}`} className="muted small ep-podcast">{e.podcast_title}</a>
                  <button className="link ep-title-text" onClick={() => (current ? toggle() : abrirVistaPrevia(e, arrastre.items, true))} title="Ver el episodio sin reproducirlo"><strong>{e.title}</strong></button>
                  <div className="muted small">
                    {fecha(e.pub_date)}{e.duration_sec ? ` · ${duracionLarga(e.duration_sec)}` : ""}{!!e.has_transcript && <> <CcBadge /></>}<NotaChip valor={e.rating} />
                    {pos > 0 && e.duration_sec ? ` · Quedan ${duracion(e.duration_sec - pos)}` : ""}
                  </div>
                  {pos > 0 && e.duration_sec > 0 && <progress max={e.duration_sec} value={pos} />}
                </div>
                <div className="ep-actions">
                  <button className="icon play-sm" title={current && player.playing ? "Pausa" : "Reproducir"}
                    onClick={() => (current ? toggle() : playEpisode(e))}>
                    {current && player.playing ? <Pause size={18} /> : <Play size={18} />}
                  </button>
                  <button className="icon" title="Reproducir a continuación (Mayús: al final de la cola)" onClick={(ev) => { ev.shiftKey ? addToQueue(e) : playNext(e); notify("Añadido a la cola"); }}><QueueNext /></button>
                  <button className="icon" title="Información" onClick={() => setInfo(e)}><InfoIcon /></button>
                  <button className="icon" title="Marcar como escuchado" onClick={() => markPlayed(e)}><Check /></button>
                  <button className="icon" title="Quitar de Novedades (sin marcarlo como escuchado)" onClick={() => dismiss(e)}><Close /></button>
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
