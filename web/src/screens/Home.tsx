import { sinEnlaces } from "../Info";
import { useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import { api, duracion, fecha, type Episode, type Hallazgo, type Lista, type Podcast } from "../api";
import { notify } from "../App";
import { confirmar, Cover, Modal, SortMenu } from "../ui";
import { leerGuardado, ordenarPodcasts, ORDENES_PODCASTS, type Orden } from "../orden";
import { onProgressSaved, play } from "../player";
import { NotaChip } from "../notas";
import { Calendar as IcoCal, Check, Close, DoneAll, Grid, Play, Plus, Refresh, Rows, Search, Trash, Warn } from "../icons";
import { Calendario } from "./Calendario";
import { refreshCounters, useCounters } from "../counters";
import { CabAcciones, JuntoAPestanas } from "../cabecera";

export function Home() {
  const [calendario, setCalendario] = useState(false);
  const [listas, setListas] = useState<Lista[]>([]);
  const [lista, setLista] = useState<number>(Number(localStorage.getItem("lista") ?? 0));
  const [podcasts, setPodcasts] = useState<Podcast[] | null>(null);
  const [cont, setCont] = useState<Episode[]>([]);
  const [url, setUrl] = useState("");
  const [busy, setBusy] = useState<string | null>(null);
  const [anadiendo, setAnadiendo] = useState(false);
  const [fallidos, setFallidos] = useState<{ titulo: string; error: string }[] | null>(null);
  const counters = useCounters();
  const [orden, setOrden] = useState<Orden>(() => leerGuardado("ordenPodcasts", ORDENES_PODCASTS, "az"));
  const elegirOrden = (o: Orden) => { localStorage.setItem("ordenPodcasts", o); setOrden(o); };
  const [hallazgos, setHallazgos] = useState<Hallazgo[] | null>(null);
  const [enLista, setEnLista] = useState(localStorage.getItem("podcastsEnLista") === "1");
  const cambiarVista = () => {
    localStorage.setItem("podcastsEnLista", enLista ? "0" : "1");
    setEnLista(!enLista);
  };

  // Al volver de un podcast, la página queda donde estaba
  useEffect(() => {
    const guardar = () => sessionStorage.setItem("scrollPodcasts", String(window.scrollY));
    window.addEventListener("scroll", guardar, { passive: true });
    return () => window.removeEventListener("scroll", guardar);
  }, []);
  const restaurado = useRef(false);
  useLayoutEffect(() => {
    if (restaurado.current || podcasts === null) return;
    restaurado.current = true;
    const y = Number(sessionStorage.getItem("scrollPodcasts") ?? 0);
    if (y > 0) window.scrollTo(0, y);
  }, [podcasts]);

  const podcastsOrd = useMemo(() => (podcasts ? ordenarPodcasts(podcasts, orden) : null), [podcasts, orden]);
  const load = () => {
    api.listas().then(setListas, () => {});
    api.podcasts(lista || undefined).then(setPodcasts, (e) => notify(e.message));
    api.continuar().then(setCont, () => {});
    refreshCounters();
  };
  useEffect(() => {
    localStorage.setItem("lista", String(lista));
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [lista]);
  useEffect(() => onProgressSaved(() => api.continuar().then(setCont, () => {})), []);

  const esDireccion = (t: string) => /:\/\//.test(t) || /^www\./i.test(t);
  const add = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!url.trim()) return;
    if (!esDireccion(url.trim())) {
      setBusy("Buscando…");
      try {
        const r = await api.buscar(url.trim());
        if (!r.length) notify("No se ha encontrado nada con ese título");
        else setHallazgos(r);
      } catch (err) {
        notify((err as Error).message);
      } finally {
        setBusy(null);
      }
      return;
    }
    await anadirFeed(url.trim());
  };
  const anadirFeed = async (feed: string) => {
    setHallazgos(null);
    setBusy("Añadiendo…");
    try {
      const p = await api.anadir(feed);
      if (lista) {
        const l = listas.find((x) => x.id === lista);
        if (l) await api.podcastsDeLista(l.id, [...l.podcasts, p.id]);
      }
      setUrl("");
      notify(`Añadido: ${p.title}`);
      load();
    } catch (err) {
      notify((err as Error).message);
    } finally {
      setBusy(null);
    }
  };

  const refreshAll = async () => {
    setBusy("Actualizando…");
    try {
      const r = await api.refrescarTodo();
      if (r.fallidos.length) setFallidos(r.fallidos.map((f) => ({ titulo: f.title, error: f.error })));
      else notify("Todo al día");
      load();
    } catch (err) {
      notify((err as Error).message);
    } finally {
      setBusy(null);
    }
  };

  const marcarEscuchado = async (p: Podcast) => {
    if (!(await confirmar({ titulo: `¿Marcar «${p.title}» como escuchado?`, texto: "Todos sus episodios quedan como escuchados y salen de Novedades.", aceptar: "Marcar" }))) return;
    await api.todoEscuchado(p.id);
    notify("Todo marcado como escuchado");
    load();
  };
  const quitar = async (p: Podcast) => {
    if (!(await confirmar({ titulo: `¿Quitar «${p.title}»?`, texto: "Se borran también sus episodios y lo que llevas escuchado.", aceptar: "Quitar podcast", peligro: true }))) return;
    await api.quitar(p.id);
    notify(`Quitado: ${p.title}`);
    load();
  };

  const playEpisode = async (e: Episode) => {
    const eps = await api.episodios(e.podcast_id);
    play(e, eps, e.podcast_title ?? "", e.podcast_image ?? null);
  };

  return (
    <div>
      <CabAcciones>
        <button className="glass-btn glass" onClick={cambiarVista} title={enLista ? "Ver en mosaico" : "Ver en lista"} aria-label={enLista ? "Ver en mosaico" : "Ver en lista"}>{enLista ? <Grid /> : <Rows />}</button>
        <button className={`glass-btn glass${busy === "Actualizando…" ? " girando" : ""}`} onClick={refreshAll} disabled={!!busy} title="Buscar episodios nuevos en todos" aria-label="Buscar episodios nuevos"><Refresh /></button>
        <button className="glass-btn glass" onClick={() => setCalendario(true)} title="Calendario" aria-label="Calendario"><IcoCal /></button>
        <button className="glass-btn glass pill" onClick={() => setAnadiendo(true)}><Plus /> Añadir</button>
      </CabAcciones>
      {calendario && <Calendario tipoInicial="podcast" onClose={() => setCalendario(false)} onAbrir={() => {}} />}
      {busy && <p className="busy">{busy}</p>}

      {(
        <div className="chips" role="tablist">
          <button className={lista === 0 ? "chip on" : "chip"} onClick={() => setLista(0)}>
            Todos{counters.sinEscuchar ? <span className="count" title="Episodios sin escuchar">{counters.sinEscuchar}</span> : null}
          </button>
          {listas.map((l) => (
            <button key={l.id} className={lista === l.id ? "chip on" : "chip"} onClick={() => setLista(l.id)}>
              {l.name}{counters.sinEscucharListas[l.id] ? <span className="count" title="Episodios sin escuchar">{counters.sinEscucharListas[l.id]}</span> : null}
            </button>
          ))}
        </div>
      )}

      {cont.length > 0 && lista === 0 && (
        <section>
          <h2>Seguir escuchando</h2>
          <div className="continue">
            {cont.map((e) => (
              <div key={e.id} className="cont-item">
                <button className="cont-card" onClick={() => playEpisode(e)} title={`Seguir: ${e.title}`}>
                  <Cover src={e.image_url ?? e.podcast_image} alt={e.title} size={64} />
                  <span>
                    <strong>{e.title}</strong>
                    <span className="muted">{e.podcast_title}</span>
                    <progress max={e.duration_sec || 1} value={e.position_ms / 1000} />
                    <span className="muted small">Quedan {duracion(Math.max(0, e.duration_sec - e.position_ms / 1000))}</span>
                  </span>
                  <span className="cont-play"><Play size={18} /></span>
                </button>
                <span className="cont-acciones">
                  <button className="glass-btn glass" title="Quitar de esta lista (se guarda dónde ibas y sigue pendiente)" aria-label="Quitar de Seguir escuchando"
                    onClick={() => { setCont((c) => c.filter((x) => x.id !== e.id)); api.ocultarContinuar(e.id).catch(() => api.continuar().then(setCont, () => {})); }}><Close /></button>
                  <button className="glass-btn glass" title="Marcar como escuchado" aria-label="Marcar como escuchado"
                    onClick={() => { setCont((c) => c.filter((x) => x.id !== e.id)); api.progreso(e.id, e.position_ms, true).catch(() => api.continuar().then(setCont, () => {})); }}><Check /></button>
                </span>
              </div>
            ))}
          </div>
        </section>
      )}

      <section>
        <JuntoAPestanas><SortMenu opciones={ORDENES_PODCASTS} valor={orden} onPick={elegirOrden} /></JuntoAPestanas>
        {podcastsOrd === null ? <p className="muted">Cargando…</p> : podcastsOrd.length === 0 ? (
          <p className="empty">{lista ? "Esta lista está vacía. Añade podcasts desde la página de cada uno (Listas…) o en la pestaña Listas." :
            "Aún no tienes podcasts. Pulsa «Añadir» para pegar la dirección de un feed o buscarlo por título (el OPML se importa en Ajustes → Podcasts)."}</p>
        ) : enLista ? (
          <ul className="podcast-rows">
            {podcastsOrd.map((p) => (
              <li key={p.id} className="card podcast-row">
                <a href={`#/podcast/${p.id}`} className="podcast-row-main">
                  <span className="glass-art small"><Cover src={p.image_url} alt={p.title} size={64} /></span>
                  <span className="podcast-row-text">
                    <strong>{p.title}</strong>
                    {p.description && <span className="muted small clamp2">{sinEnlaces(texto(p.description))}</span>}
                    <span className="small">
                      {p.sin_escuchar > 0 && <span className="accent-text"><b>{p.sin_escuchar} sin escuchar</b> · </span>}
                      <span className="muted">{p.total === 1 ? "1 episodio" : `${p.total} episodios`}{p.latest ? ` · último: ${fecha(p.latest)}` : ""}</span>
                      <NotaChip valor={p.nota_media} media n={p.valorados} />
                      {p.last_error && <span className="error" title={p.last_error}> · no se pudo actualizar</span>}
                    </span>
                  </span>
                </a>
                <span className="podcast-row-actions">
                  <button className="icon" title="Marcar todo como escuchado" onClick={() => marcarEscuchado(p)}><DoneAll /></button>
                  <button className="icon danger" title="Quitar podcast" onClick={() => quitar(p)}><Trash /></button>
                </span>
              </li>
            ))}
          </ul>
        ) : (
          <div className="grid">
            {podcastsOrd.map((p) => (
              <a key={p.id} href={`#/podcast/${p.id}`} className="tile">
                <span className="glass-art"><Cover src={p.image_url} alt={p.title} /></span>
                {p.sin_escuchar > 0 && <span className="badge" title="Episodios sin escuchar">{p.sin_escuchar > 999 ? "999+" : p.sin_escuchar}</span>}
                {p.last_error && <span className="badge warn" title={`No se pudo actualizar: ${p.last_error}`}><Warn /></span>}
                <span className="tile-title">{p.title}</span>
              </a>
            ))}
          </div>
        )}
      </section>

      {hallazgos && (
        <Modal title="Resultados" onClose={() => setHallazgos(null)} className="search-results">
          <ul className="found">
            {hallazgos.map((h) => (
              <li key={h.fuente + h.feedUrl}>
                <Cover src={h.imageUrl} alt={h.title} size={52} />
                <span className="found-text"><strong>{h.title}</strong><span className="muted small">{[h.author, h.fuente].filter(Boolean).join(" · ")}</span></span>
                <button className="primary" onClick={() => anadirFeed(h.feedUrl)}>Añadir</button>
              </li>
            ))}
          </ul>
        </Modal>
      )}
      {anadiendo && (
        <Modal title="Añadir un podcast" onClose={() => setAnadiendo(false)}>
          <form onSubmit={async (e) => { await add(e); setAnadiendo(false); }} className="addfeed">
            <input autoFocus type="text" placeholder="Título del podcast o dirección del feed" value={url} onChange={(e) => setUrl(e.target.value)} aria-label="Título del podcast o dirección del feed" />
            <button className="primary" disabled={!!busy || !url.trim()}>{url.trim() && !esDireccion(url.trim()) ? <><Search /> Buscar</> : "Añadir"}</button>
          </form>
          <p className="muted small">Escribe el título para buscarlo (Apple Podcasts y fyyd) o pega la dirección del feed.</p>
        </Modal>
      )}
      {fallidos && (
        <Modal title="No se pudieron leer" onClose={() => setFallidos(null)}>
          <ul className="failed">
            {fallidos.map((f, i) => <li key={i}><strong>{f.titulo}</strong><br /><span className="muted small">{f.error}</span></li>)}
          </ul>
        </Modal>
      )}
    </div>
  );
}

/** Quita el HTML de una descripción (para la vista en lista). */
function texto(html: string): string {
  const d = new DOMParser().parseFromString(html, "text/html");
  return (d.body.textContent ?? "").replace(/\s+/g, " ").trim();
}
