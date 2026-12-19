import { useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import { api, duracion, fecha, type Episode, type Hallazgo, type Lista, type Podcast } from "../api";
import { notify } from "../App";
import { confirmar, Cover, Modal, SortMenu } from "../ui";
import { leerGuardado, ordenarPodcasts, ORDENES_PODCASTS, type Orden } from "../orden";
import { onProgressSaved, play } from "../player";
import { NotaChip } from "../notas";
import { Check, Close, DoneAll, Grid, Play, Plus, Refresh, Rows, Search, Trash, Warn } from "../icons";
import { refreshCounters, useCounters } from "../counters";

export function Home() {
  const [listas, setListas] = useState<Lista[]>([]);
  const [lista, setLista] = useState<number>(Number(localStorage.getItem("lista") ?? 0));
  const [podcasts, setPodcasts] = useState<Podcast[] | null>(null);
  const [cont, setCont] = useState<Episode[]>([]);
  const [url, setUrl] = useState("");
  const [busy, setBusy] = useState<string | null>(null);
  const [opml, setOpml] = useState<{ texto: string; nombre: string } | null>(null);
  const [fallidos, setFallidos] = useState<{ titulo: string; error: string }[] | null>(null);
  const file = useRef<HTMLInputElement>(null);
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

  const pickOpml = async (f: File | undefined) => {
    if (!f) return;
    const texto = await f.text();
    setOpml({ texto, nombre: "" });
    if (file.current) file.current.value = "";
  };
  const importOpml = async () => {
    if (!opml) return;
    const { texto, nombre } = opml;
    setOpml(null);
    setBusy("Importando… (puede tardar un poco)");
    try {
      const r = await api.importarOpml(texto, nombre.trim() || undefined);
      notify(`Importados ${r.añadidos} podcasts`);
      if (r.fallidos.length) setFallidos(r.fallidos.map((x) => ({ titulo: x.titulo ?? x.url, error: x.error })));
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
      <div className="toolbar">
        <h1 className="large-title">Podcasts</h1>
      </div>
      <div className="toolbar">
        <form onSubmit={add} className="addfeed">
          <input type="text" placeholder="Título del podcast o dirección del feed" value={url} onChange={(e) => setUrl(e.target.value)} aria-label="Título del podcast o dirección del feed" />
          <button className="primary" disabled={!!busy}>{url.trim() && !esDireccion(url.trim()) ? <><Search /> Buscar</> : "Añadir"}</button>
        </form>
        <div className="toolbar-actions">
          <button onClick={refreshAll} disabled={!!busy} title="Buscar episodios nuevos en todos"><Refresh /> Buscar nuevos</button>
          <button onClick={() => file.current?.click()} disabled={!!busy}>Importar OPML</button>
          <a className="button" href={`/api/opml${lista ? `?lista=${lista}` : ""}`} download>Exportar OPML</a>
          <input ref={file} type="file" accept=".opml,.xml,text/xml,text/x-opml,application/xml" hidden onChange={(e) => pickOpml(e.target.files?.[0])} />
        </div>
      </div>
      {busy && <p className="busy">{busy}</p>}

      {listas.length > 0 && (
        <div className="chips" role="tablist">
          <button className={lista === 0 ? "chip on" : "chip"} onClick={() => setLista(0)}>
            Todos{counters.novedades ? <span className="count" title="Nuevos">{counters.novedades}</span> : null}
          </button>
          {listas.map((l) => (
            <button key={l.id} className={lista === l.id ? "chip on" : "chip"} onClick={() => setLista(l.id)}>
              {l.name}{counters.listas[l.id] ? <span className="count" title="Nuevos">{counters.listas[l.id]}</span> : null}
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
        <div className="section-head">
          <h2>{lista ? listas.find((l) => l.id === lista)?.name ?? "Podcasts" : "Podcasts"}</h2>
          <SortMenu opciones={ORDENES_PODCASTS} valor={orden} onPick={elegirOrden} />
          <button className="glass-btn glass" onClick={cambiarVista} title={enLista ? "Ver en mosaico" : "Ver en lista"}
            aria-label={enLista ? "Ver en mosaico" : "Ver en lista"}>{enLista ? <Grid /> : <Rows />}</button>
        </div>
        {podcastsOrd === null ? <p className="muted">Cargando…</p> : podcastsOrd.length === 0 ? (
          <p className="empty">{lista ? "Esta lista está vacía. Añade podcasts desde la página de cada uno (Listas…) o en la pestaña Listas." :
            "Aún no tienes podcasts. Pega arriba la dirección de un feed o importa el OPML de tu reproductor."}</p>
        ) : enLista ? (
          <ul className="podcast-rows">
            {podcastsOrd.map((p) => (
              <li key={p.id} className="card podcast-row">
                <a href={`#/podcast/${p.id}`} className="podcast-row-main">
                  <span className="glass-art small"><Cover src={p.image_url} alt={p.title} size={64} /></span>
                  <span className="podcast-row-text">
                    <strong>{p.title}</strong>
                    {p.description && <span className="muted small clamp2">{texto(p.description)}</span>}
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
      {opml && (
        <Modal title="Importar OPML" onClose={() => setOpml(null)} actions={<>
          <button onClick={() => setOpml(null)}>Cancelar</button>
          <button className="primary" onClick={importOpml}>Importar</button>
        </>}>
          <p>Se añadirán los podcasts del fichero que aún no tengas.</p>
          <label>Guardarlos también como lista (opcional)
            <input placeholder="Nombre de la lista" value={opml.nombre} onChange={(e) => setOpml({ ...opml, nombre: e.target.value })} />
          </label>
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
