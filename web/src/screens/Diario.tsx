// Series y películas: tu diario (pendiente, viendo, visto), con la nota de 10 estrellas, un comentario y, en las series, los capítulos vistos.
// Se busca en TMDB (títulos y carátulas en español); si no sale, se puede añadir a mano.
import { useEffect, useMemo, useState } from "react";
import { api, type CapituloTmdb, type DetalleTmdb, type EstadoMedia, type ItemDiario, type ResultadoTmdb, type TipoMedia } from "../api";
import { Estrellas, NotaChip } from "../notas";
import { Modal, confirmar } from "../ui";
import { Plus, Search, Trash } from "../icons";
import { notify } from "../App";

const NOMBRES: Record<TipoMedia, { plural: string; uno: string; ver: string }> = {
  tv: { plural: "Series", uno: "serie", ver: "viendo" },
  movie: { plural: "Películas", uno: "película", ver: "viendo" },
};
const ESTADOS: { id: EstadoMedia | "todo"; nombre: string }[] = [
  { id: "todo", nombre: "Todo" }, { id: "viendo", nombre: "Viendo" }, { id: "pendiente", nombre: "Pendiente" }, { id: "visto", nombre: "Visto" },
];
const errorTxt = (e: unknown) => (e instanceof Error ? e.message : String(e));

export function Diario({ tipo }: { tipo: TipoMedia }) {
  const n = NOMBRES[tipo];
  const [items, setItems] = useState<ItemDiario[] | null>(null);
  const [filtro, setFiltro] = useState<EstadoMedia | "todo">("todo");
  const [abierto, setAbierto] = useState<number | null>(null);
  const [anadiendo, setAnadiendo] = useState(false);

  const cargar = () => api.diario(tipo).then(setItems, (e) => { notify(errorTxt(e)); setItems([]); });
  useEffect(() => { setItems(null); setFiltro("todo"); cargar(); }, [tipo]);

  const vistos = useMemo(() => (items ?? []).filter((i) => filtro === "todo" || i.estado === filtro), [items, filtro]);
  const actual = items?.find((i) => i.id === abierto) ?? null;
  const reemplazar = (it: ItemDiario) => setItems((l) => (l ?? []).map((x) => (x.id === it.id ? it : x)));

  return (
    <div>
      <div className="toolbar">
        <h1 className="large-title">{n.plural}</h1>
        <button className="glass-btn glass pill" onClick={() => setAnadiendo(true)}><Plus /> Añadir</button>
      </div>
      <nav className="segmented glass" aria-label="Estado">
        {ESTADOS.map((e) => <button key={e.id} className={`seg${filtro === e.id ? " is-on" : ""}`} onClick={() => setFiltro(e.id)}>{e.nombre}</button>)}
      </nav>
      {items === null ? <p className="muted">Cargando…</p> : vistos.length === 0 ? (
        <div className="empty card">
          <p><strong>{items.length === 0 ? `Aún no hay ninguna ${n.uno}.` : "Nada con ese estado."}</strong></p>
          <p className="muted">Pulsa «Añadir» para buscarla en TMDB o apuntarla a mano.</p>
        </div>
      ) : (
        <div className="grid diario-grid">
          {vistos.map((i) => (
            <button key={i.id} className="tile diario-tile" onClick={() => setAbierto(i.id)}>
              <Poster src={i.poster} alt={i.titulo} />
              <span className="tile-title">{i.titulo}</span>
              <span className="tile-sub muted small">{[i.anio || null, i.estado === "visto" ? "Visto" : i.estado === "viendo" ? "Viendo" : "Pendiente"].filter(Boolean).join(" · ")}</span>
              <NotaChip valor={i.nota} />
            </button>
          ))}
        </div>
      )}
      {anadiendo && <Anadir tipo={tipo} onClose={() => setAnadiendo(false)} onHecho={(it) => { setAnadiendo(false); cargar().then(() => setAbierto(it.id)); }} />}
      {actual && <Ficha item={actual} onClose={() => setAbierto(null)} onCambio={reemplazar} onBorrado={() => { setAbierto(null); cargar(); }} />}
    </div>
  );
}

function Poster({ src, alt }: { src: string | null; alt: string }) {
  return src ? <img className="diario-poster" src={src} alt={alt} loading="lazy" /> : <div className="diario-poster sin" aria-hidden="true">{alt.slice(0, 1).toUpperCase()}</div>;
}

// ───────── Añadir: buscar en TMDB o a mano ─────────
function Anadir({ tipo, onClose, onHecho }: { tipo: TipoMedia; onClose: () => void; onHecho: (i: ItemDiario) => void }) {
  const n = NOMBRES[tipo];
  const [clave, setClave] = useState<boolean | null>(null);
  const [q, setQ] = useState("");
  const [res, setRes] = useState<ResultadoTmdb[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [mano, setMano] = useState(false);
  const [titulo, setTitulo] = useState("");
  const [anio, setAnio] = useState("");
  const [busy, setBusy] = useState(false);
  useEffect(() => { api.tmdb().then((t) => setClave(t.tieneClave), () => setClave(false)); }, []);

  const buscar = async () => {
    if (!q.trim()) return;
    setBusy(true); setError(null);
    try { setRes(await api.tmdbBuscar(q, tipo)); } catch (e) { setError(errorTxt(e)); }
    setBusy(false);
  };
  const elegir = async (r: ResultadoTmdb) => {
    setBusy(true);
    try {
      let total = 0;
      if (tipo === "tv") total = await api.tmdbDetalle("tv", r.tmdbId).then((d: DetalleTmdb) => d.totalEps, () => 0);
      onHecho(await api.diarioNuevo({ tipo, tmdb_id: r.tmdbId, titulo: r.titulo, anio: r.anio, poster: r.poster, sinopsis: r.sinopsis, total_eps: total }));
    } catch (e) { setError(errorTxt(e)); setBusy(false); }
  };
  const aMano = async () => {
    if (!titulo.trim()) return;
    setBusy(true);
    try { onHecho(await api.diarioNuevo({ tipo, titulo: titulo.trim(), anio: parseInt(anio, 10) || 0 })); } catch (e) { setError(errorTxt(e)); setBusy(false); }
  };

  return (
    <Modal title={`Añadir ${n.uno}`} onClose={onClose} className="diario-modal">
      {clave === false && (
        <p className="muted small">Para buscar hace falta la clave gratuita de TMDB: <a href="#/ajustes">Ajustes → General</a> te explica cómo conseguirla. Mientras tanto puedes añadirla a mano.</p>
      )}
      {clave && !mano && (
        <>
          <form className="buscar-form" onSubmit={(e) => { e.preventDefault(); buscar(); }}>
            <input autoFocus value={q} onChange={(e) => setQ(e.target.value)} placeholder={`Título de la ${n.uno}`} />
            <button className="glass-btn glass pill" disabled={busy}><Search /> Buscar</button>
          </form>
          {res && res.length === 0 && <p className="muted">No hay resultados.</p>}
          <ul className="resultados">
            {(res ?? []).map((r) => (
              <li key={r.tmdbId}>
                <button className="resultado" onClick={() => elegir(r)} disabled={busy}>
                  <Poster src={r.poster} alt={r.titulo} />
                  <span><strong>{r.titulo}</strong>{r.anio ? ` (${r.anio})` : ""}<br /><span className="muted small">{r.sinopsis.slice(0, 140)}{r.sinopsis.length > 140 ? "…" : ""}</span></span>
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
      {(mano || clave === false) && (
        <div className="mano">
          <label>Título<input value={titulo} onChange={(e) => setTitulo(e.target.value)} /></label>
          <label>Año<input value={anio} inputMode="numeric" onChange={(e) => setAnio(e.target.value)} /></label>
          <button className="primary pill-strong" onClick={aMano} disabled={busy || !titulo.trim()}>Añadir a mano</button>
        </div>
      )}
      {clave && <button className="link" onClick={() => setMano(!mano)}>{mano ? "Volver a buscar en TMDB" : "No sale: añadir a mano"}</button>}
      {error && <p className="error">{error}</p>}
    </Modal>
  );
}

// ───────── Ficha ─────────
function Ficha({ item, onClose, onCambio, onBorrado }: { item: ItemDiario; onClose: () => void; onCambio: (i: ItemDiario) => void; onBorrado: () => void }) {
  const [comentario, setComentario] = useState(item.comentario);
  useEffect(() => setComentario(item.comentario), [item.id]);
  const cambiar = (b: Partial<ItemDiario>) => api.diarioCambiar(item.id, b).then(onCambio, (e) => notify(errorTxt(e)));
  const borrar = async () => {
    if (!(await confirmar({ titulo: `¿Quitar «${item.titulo}» del diario?`, texto: "Se borran también tu nota y tu comentario.", aceptar: "Quitar", peligro: true }))) return;
    await api.diarioBorrar(item.id).catch((e) => notify(errorTxt(e)));
    onBorrado();
  };
  return (
    <Modal title={item.titulo} onClose={onClose} className="diario-modal" actions={<>
      <button className="danger" onClick={borrar}><Trash /> Quitar</button><button onClick={onClose}>Cerrar</button></>}>
      <div className="ficha-cab">
        <Poster src={item.poster} alt={item.titulo} />
        <div>
          <p className="muted small">{[item.anio || null, item.tmdb_id ? "TMDB" : "A mano"].filter(Boolean).join(" · ")}</p>
          <div className="segmented glass" role="radiogroup" aria-label="Estado">
            {(["pendiente", "viendo", "visto"] as EstadoMedia[]).map((e) => (
              <button key={e} role="radio" aria-checked={item.estado === e} className={`seg${item.estado === e ? " is-on" : ""}`} onClick={() => cambiar({ estado: e })}>
                {e === "pendiente" ? "Pendiente" : e === "viendo" ? "Viendo" : "Visto"}
              </button>
            ))}
          </div>
          <h3>Tu nota</h3>
          <Estrellas valor={item.nota} onChange={(v) => cambiar({ nota: v })} size={22} />
        </div>
      </div>
      {item.sinopsis && <p className="sinopsis">{item.sinopsis}</p>}
      <label className="comentario">Tu comentario
        <textarea rows={3} value={comentario} onChange={(e) => setComentario(e.target.value)} onBlur={() => comentario !== item.comentario && cambiar({ comentario })} placeholder="Qué te ha parecido…" />
      </label>
      {item.tipo === "tv" && <Progreso item={item} cambiar={cambiar} />}
    </Modal>
  );
}

/** Capítulos vistos por temporada (necesita TMDB para saber cuántos hay). */
function Progreso({ item, cambiar }: { item: ItemDiario; cambiar: (b: Partial<ItemDiario>) => void }) {
  const [det, setDet] = useState<DetalleTmdb | null | false>(null);
  const [abierta, setAbierta] = useState<number | null>(null);
  const [caps, setCaps] = useState<CapituloTmdb[]>([]);
  useEffect(() => { if (item.tmdb_id) api.tmdbDetalle("tv", item.tmdb_id).then(setDet, () => setDet(false)); else setDet(false); }, [item.id]);
  useEffect(() => { if (abierta !== null) api.tmdbTemporada(item.tmdb_id, abierta).then(setCaps, () => setCaps([])); }, [abierta]);
  const vistos = new Set(item.eps);
  const guardar = (s: Set<string>, total = item.total_eps) => cambiar({ eps: [...s], total_eps: total });

  if (det === null) return <p className="muted small">Cargando capítulos…</p>;
  if (det === false) return <p className="muted small">{item.tmdb_id ? "No se han podido leer los capítulos (revisa la clave de TMDB)." : "Esta serie está añadida a mano: puedes marcarla como vista, pero sin lista de capítulos."}</p>;
  return (
    <div className="progreso">
      <h3>Capítulos <span className="muted small">{vistos.size}/{det.totalEps ?? 0}</span></h3>
      {(det.temporadas ?? []).map((t) => {
        const hechos = [...vistos].filter((k) => k.startsWith(`${t.n}x`)).length;
        return (
          <div key={t.n} className="temporada">
            <button className="temporada-cab" onClick={() => setAbierta(abierta === t.n ? null : t.n)}>
              <span>Temporada {t.n}</span><span className="muted small">{hechos}/{t.capitulos}</span>
            </button>
            {abierta === t.n && (
              <div className="temporada-caps">
                <button className="link" onClick={() => {
                  const s = new Set(vistos); const completa = hechos >= t.capitulos;
                  caps.forEach((c) => (completa ? s.delete(`${t.n}x${c.n}`) : s.add(`${t.n}x${c.n}`)));
                  guardar(s, det.totalEps);
                }}>{hechos >= t.capitulos ? "Desmarcar la temporada" : "Marcar la temporada entera"}</button>
                {caps.map((c) => (
                  <label key={c.n} className="check">
                    <input type="checkbox" checked={vistos.has(`${t.n}x${c.n}`)} onChange={(e) => {
                      const s = new Set(vistos); const k = `${t.n}x${c.n}`;
                      if (e.target.checked) s.add(k); else s.delete(k);
                      guardar(s, det.totalEps);
                    }} /> {c.n}. {c.titulo || "Sin título"}
                  </label>
                ))}
              </div>
            )}
          </div>
        );
      })}
    </div>
  );
}
