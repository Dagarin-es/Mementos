import { useEffect, useRef, useState } from "react";
import { api, duracion, type Episode, type Lista, type Podcast } from "../api";
import { notify } from "../App";
import { Cover, Modal } from "../ui";
import { onProgressSaved, play } from "../player";
import { Play, Refresh, Warn } from "../icons";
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

  const add = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!url.trim()) return;
    setBusy("Añadiendo…");
    try {
      const p = await api.anadir(url.trim());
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
          <input type="url" placeholder="Pega la dirección del feed RSS" value={url} onChange={(e) => setUrl(e.target.value)} aria-label="Dirección del feed" />
          <button className="primary" disabled={!!busy}>Añadir</button>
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
              <button key={e.id} className="cont-card" onClick={() => playEpisode(e)} title={`Seguir: ${e.title}`}>
                <Cover src={e.image_url ?? e.podcast_image} alt={e.title} size={64} />
                <span>
                  <strong>{e.title}</strong>
                  <span className="muted">{e.podcast_title}</span>
                  <progress max={e.duration_sec || 1} value={e.position_ms / 1000} />
                  <span className="muted small">Quedan {duracion(Math.max(0, e.duration_sec - e.position_ms / 1000))}</span>
                </span>
                <span className="cont-play"><Play size={18} /></span>
              </button>
            ))}
          </div>
        </section>
      )}

      <section>
        <h2>{lista ? listas.find((l) => l.id === lista)?.name ?? "Podcasts" : "Podcasts"}</h2>
        {podcasts === null ? <p className="muted">Cargando…</p> : podcasts.length === 0 ? (
          <p className="empty">{lista ? "Esta lista está vacía. Añade podcasts desde la página de cada uno (Listas…) o en la pestaña Listas." :
            "Aún no tienes podcasts. Pega arriba la dirección de un feed o importa el OPML de tu reproductor."}</p>
        ) : (
          <div className="grid">
            {podcasts.map((p) => (
              <a key={p.id} href={`#/podcast/${p.id}`} className="tile">
                <Cover src={p.image_url} alt={p.title} />
                {(counters.podcasts[p.id] ?? 0) > 0 && <span className="badge" title="Episodios nuevos">{counters.podcasts[p.id]}</span>}
                {p.last_error && <span className="badge warn" title={`No se pudo actualizar: ${p.last_error}`}><Warn /></span>}
                <span className="tile-title">{p.title}</span>
              </a>
            ))}
          </div>
        )}
      </section>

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
