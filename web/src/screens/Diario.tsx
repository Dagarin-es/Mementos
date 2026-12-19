// Series y películas: tu diario (pendiente, viendo, visto), con corazón, fecha de visionado, la nota de 10 estrellas, un comentario y, en las series, los capítulos vistos.
// Se busca en TMDB (títulos y carátulas en español); si no sale, se puede añadir a mano. Nota y comentario solo salen cuando está vista.
import { useEffect, useMemo, useState } from "react";
import { api, type CapituloTmdb, type DetalleTmdb, type EstadoMedia, type InfoSerie, type ItemDiario, type ResultadoTmdb, type TipoMedia } from "../api";
import { Estrellas, NotaChip } from "../notas";
import { Modal, confirmar } from "../ui";
import { Back, Calendar, Grid, Heart, Plus, Rows, Search, Sync, Trash } from "../icons";
import { notify } from "../App";

const NOMBRES: Record<TipoMedia, { plural: string; uno: string }> = {
  tv: { plural: "Series", uno: "serie" },
  movie: { plural: "Películas", uno: "película" },
};
type Filtro = EstadoMedia | "todo" | "corazon";
const ESTADOS: { id: Filtro; nombre: string }[] = [
  { id: "todo", nombre: "Todo" }, { id: "viendo", nombre: "Viendo" }, { id: "pendiente", nombre: "Pendiente" }, { id: "visto", nombre: "Visto" }, { id: "dejada", nombre: "Dejadas" }, { id: "corazon", nombre: "" },
];
const TXT_ESTADO: Record<EstadoMedia, string> = { pendiente: "Pendiente", viendo: "Viendo", visto: "Visto", dejada: "Dejada" };
const errorTxt = (e: unknown) => (e instanceof Error ? e.message : String(e));

// ───────── Fechas (siempre a mediodía local, para que ningún huso horario cambie el día) ─────────
const pad = (n: number) => String(n).padStart(2, "0");
export const aInput = (ms: number) => { const d = new Date(ms); return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`; };
export const deInput = (s: string) => new Date(`${s}T12:00:00`).getTime();
const fechaTxt = (ms: number) => new Date(ms).toLocaleDateString("es-ES", { day: "numeric", month: "long", year: "numeric" });
const estrenoMs = (s: string) => (/^\d{4}-\d{2}-\d{2}/.test(s) ? deInput(s.slice(0, 10)) : 0);
const hoyMs = () => deInput(aInput(Date.now()));
const fCorta = (ms: number) => new Date(ms).toLocaleDateString("es-ES", { day: "numeric", month: "short", year: "numeric" });
/** Última vez que viste algo de ella: el último capítulo con fecha (series) o la fecha de visionado. */
const ultimaVez = (i: ItemDiario) => Math.max(0, i.visto_en || 0, ...Object.values(i.eps_fechas ?? {}));

export function Diario({ tipo }: { tipo: TipoMedia }) {
  const n = NOMBRES[tipo];
  const [items, setItems] = useState<ItemDiario[] | null>(null);
  const [filtro, setFiltro] = useState<Filtro>("todo");
  const [abierto, setAbierto] = useState<number | null>(null);
  const [anadiendo, setAnadiendo] = useState(false);
  const [calendario, setCalendario] = useState(false);
  const [lista, setLista] = useState(localStorage.getItem("mementos-diario-vista") === "lista");

  const [info, setInfo] = useState<Record<number, InfoSerie>>({});
  const [sinc, setSinc] = useState(false);
  const cargar = () => api.diario(tipo).then(setItems, (e) => { notify(errorTxt(e)); setItems([]); });
  useEffect(() => { setItems(null); setFiltro("todo"); setInfo({}); cargar(); if (tipo === "tv") api.infoSeries().then(setInfo, () => {}); }, [tipo]);
  const sincronizar = async () => {
    if (sinc) return;
    try {
      const t = await api.trakt();
      if (!t.conectado) { notify("Trakt no está conectado: se conecta en Ajustes → Trakt."); location.hash = "#/ajustes"; return; }
      setSinc(true);
      let p = await api.traktTraer();
      while (p.estado === "corriendo") { await new Promise((r) => setTimeout(r, 1500)); p = await api.traktProgreso(); }
      await cargar();
      notify(p.estado === "error" ? p.mensaje : `Trakt: ${p.nuevos} nuevos y ${p.actualizados} actualizados.`);
    } catch (e) { notify(errorTxt(e)); }
    setSinc(false);
  };

  const vistos = useMemo(() => (items ?? []).filter((i) => filtro === "todo" || (filtro === "corazon" ? i.liked : i.estado === filtro)), [items, filtro]);
  const actual = items?.find((i) => i.id === abierto) ?? null;
  const reemplazar = (it: ItemDiario) => setItems((l) => (l ?? []).map((x) => (x.id === it.id ? it : x)));
  const cambiarVista = () => { localStorage.setItem("mementos-diario-vista", lista ? "mosaico" : "lista"); setLista(!lista); };
  const sub = (i: ItemDiario) => [i.anio || null, TXT_ESTADO[i.estado]].filter(Boolean).join(" · ");

  return (
    <div>
      <div className="toolbar">
        <h1 className="large-title">{n.plural}</h1>
        <div className="row">
          <button className={`glass-btn glass${sinc ? " girando" : ""}`} onClick={sincronizar} disabled={sinc} title="Sincronizar con Trakt" aria-label="Sincronizar con Trakt"><Sync /></button>
          <button className="glass-btn glass" onClick={() => setCalendario(true)} title="Calendario de lo visto" aria-label="Calendario de lo visto"><Calendar /></button>
          <button className="glass-btn glass" onClick={cambiarVista} title={lista ? "Ver en mosaico" : "Ver en lista"} aria-label={lista ? "Ver en mosaico" : "Ver en lista"}>{lista ? <Grid /> : <Rows />}</button>
          <button className="glass-btn glass pill" onClick={() => setAnadiendo(true)}><Plus /> Añadir</button>
        </div>
      </div>
      <nav className="segmented glass" aria-label="Estado">
        {ESTADOS.map((e) => (
          <button key={e.id} className={`seg${filtro === e.id ? " is-on" : ""}`} onClick={() => setFiltro(e.id)} aria-label={e.id === "corazon" ? "Favoritas" : e.nombre} title={e.id === "corazon" ? "Favoritas" : undefined}>
            {e.id === "corazon" ? <Heart on={filtro === "corazon"} size={18} /> : e.nombre}
          </button>
        ))}
      </nav>
      {items === null ? <p className="muted">Cargando…</p> : vistos.length === 0 ? (
        <div className="empty card">
          <p><strong>{items.length === 0 ? `Aún no hay ninguna ${n.uno}.` : filtro === "corazon" ? "Aún no has marcado ninguna con el corazón." : "Nada con ese estado."}</strong></p>
          <p className="muted">Pulsa «Añadir» para buscarla en TMDB o apuntarla a mano.</p>
        </div>
      ) : lista ? (
        <ul className="diario-lista">
          {vistos.map((i) => (
            <li key={i.id}>
              <button className="diario-fila" onClick={() => setAbierto(i.id)}>
                <Poster src={i.poster} alt={i.titulo} />
                <span className="diario-fila-txt"><strong>{i.titulo}</strong><span className="muted small">{sub(i)}</span></span>
                <Datos i={i} inf={info[i.tmdb_id]} />
              </button>
            </li>
          ))}
        </ul>
      ) : (
        <div className="grid diario-grid">
          {vistos.map((i) => (
            <button key={i.id} className="tile diario-tile" onClick={() => setAbierto(i.id)}>
              <span className="diario-caja"><Poster src={i.poster} alt={i.titulo} />{i.liked && <span className="diario-cor sobre" aria-label="Favorita"><Heart on size={16} /></span>}</span>
              <span className="tile-title">{i.titulo}</span>
              <span className="tile-sub muted small">{sub(i)}</span>
              <NotaChip valor={i.nota} />
            </button>
          ))}
        </div>
      )}
      {anadiendo && <Anadir tipo={tipo} onClose={() => setAnadiendo(false)} onHecho={(it) => { setAnadiendo(false); cargar().then(() => setAbierto(it.id)); }} />}
      {calendario && items && <Calendario items={items} tipo={tipo} onClose={() => setCalendario(false)} onAbrir={(id) => { setCalendario(false); setAbierto(id); }} />}
      {actual && <Ficha item={actual} onClose={() => setAbierto(null)} onCambio={reemplazar} onBorrado={() => { setAbierto(null); cargar(); }} />}
    </div>
  );
}

/** Parte derecha de cada fila de la lista: temporadas, capítulos, última vez, próxima emisión, nota y corazón. */
function Datos({ i, inf }: { i: ItemDiario; inf?: InfoSerie }) {
  const ult = ultimaVez(i);
  const prox = i.tipo === "tv" && inf?.proxima && i.estado !== "dejada" ? estrenoMs(inf.proxima) : 0;
  return (
    <span className="diario-der">
      <span className="diario-datos small muted">
        {i.tipo === "tv" && <span>{inf ? `${inf.temporadas} ${inf.temporadas === 1 ? "temporada" : "temporadas"} · ` : ""}{i.eps.length}{i.total_eps ? `/${i.total_eps}` : ""} cap.</span>}
        {ult > 0 && <span>{i.estado === "dejada" ? "Dejada tras" : "Última vez"}: {fCorta(ult)}</span>}
        {prox > 0 && <span className="diario-prox">Próxima: {fCorta(prox)}{inf!.proximaT ? ` (T${inf!.proximaT}·E${inf!.proximaE})` : ""}</span>}
      </span>
      <span className="diario-marcas"><NotaChip valor={i.nota} />{i.liked && <span className="diario-cor" aria-label="Favorita"><Heart on size={16} /></span>}</span>
    </span>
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
      onHecho(await api.diarioNuevo({ tipo, tmdb_id: r.tmdbId, titulo: r.titulo, anio: r.anio, poster: r.poster, sinopsis: r.sinopsis, estreno: r.estreno, total_eps: total }));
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

// ───────── Preguntar la fecha: estreno, hoy u otra ─────────
type Eleccion = "estreno" | number;
function PedirFecha({ titulo, estreno, estrenoTxt, onElegir, onClose }: { titulo: string; estreno?: boolean; estrenoTxt?: string; onElegir: (e: Eleccion) => void; onClose: () => void }) {
  const [otra, setOtra] = useState(aInput(Date.now()));
  return (
    <Modal title={titulo} onClose={onClose} className="fecha-modal">
      <div className="fecha-opciones">
        {estreno && <button className="glass-btn glass pill" onClick={() => onElegir("estreno")}>{estrenoTxt ?? "Día de estreno"}</button>}
        <button className="glass-btn glass pill" onClick={() => onElegir(hoyMs())}>Hoy</button>
        <div className="fecha-otra">
          <input type="date" value={otra} max={aInput(Date.now() + 86_400_000)} onChange={(e) => setOtra(e.target.value)} aria-label="Otra fecha" />
          <button className="primary pill-strong" disabled={!otra} onClick={() => onElegir(deInput(otra))}>Esa fecha</button>
        </div>
      </div>
    </Modal>
  );
}

// ───────── Ficha ─────────
function Ficha({ item, onClose, onCambio, onBorrado }: { item: ItemDiario; onClose: () => void; onCambio: (i: ItemDiario) => void; onBorrado: () => void }) {
  const [comentario, setComentario] = useState(item.comentario);
  const [pidiendo, setPidiendo] = useState<"visto" | "fecha" | null>(null);
  const [ocupado, setOcupado] = useState(false);
  useEffect(() => setComentario(item.comentario), [item.id]);
  const cambiar = (b: Partial<ItemDiario>) => api.diarioCambiar(item.id, b).then(onCambio, (e) => notify(errorTxt(e)));
  const borrar = async () => {
    if (!(await confirmar({ titulo: `¿Quitar «${item.titulo}» del diario?`, texto: "Se borran también tu nota y tu comentario.", aceptar: "Quitar", peligro: true }))) return;
    await api.diarioBorrar(item.id).catch((e) => notify(errorTxt(e)));
    onBorrado();
  };
  const f0 = estrenoMs(item.estreno);
  const conCapitulos = item.tipo === "tv" && item.tmdb_id > 0;

  /** Marca todos los capítulos ya emitidos: con la fecha de estreno de cada uno, o con la fecha elegida. Los que ya tenían fecha la conservan. */
  const marcarSerieEntera = async (e: Eleccion) => {
    setOcupado(true);
    try {
      const det = await api.tmdbDetalle("tv", item.tmdb_id);
      const hoy = hoyMs(); const eps = new Set(item.eps); const f = { ...item.eps_fechas };
      const ultima = det.temporadas[det.temporadas.length - 1]?.n; let sinEmitir = 0;
      for (const t of det.temporadas) {
        const caps = await api.tmdbTemporada(item.tmdb_id, t.n);
        for (const c of caps) {
          const k = `${t.n}x${c.n}`; const est = estrenoMs(c.fecha);
          if (est > hoy || (est === 0 && t.n === ultima)) { sinEmitir++; continue; } // todavía sin emitir
          eps.add(k); if (!f[k]) f[k] = e === "estreno" ? est || hoy : e;
        }
      }
      await cambiar({ estado: "viendo", eps: [...eps], eps_fechas: f, total_eps: det.totalEps });
      if (sinEmitir) notify(`Hay ${sinEmitir} capítulos sin emitir: la serie sigue en «Viendo».`);
    } catch (err) {
      notify(`No se han podido leer los capítulos (${errorTxt(err)}). Se marca como vista con una sola fecha.`);
      await cambiar({ estado: "visto", visto_en: e === "estreno" ? f0 || hoyMs() : e });
    }
    setOcupado(false);
  };
  const elegida = (e: Eleccion) => {
    const modo = pidiendo; setPidiendo(null);
    if (modo === "visto" && conCapitulos) { marcarSerieEntera(e); return; }
    const ms = e === "estreno" ? f0 : e;
    cambiar(modo === "visto" ? { estado: "visto", visto_en: ms } : { visto_en: ms });
  };
  const alEstado = (e: EstadoMedia) => { if (e === item.estado) return; if (e === "visto") setPidiendo("visto"); else cambiar({ estado: e }); };
  const corazon = (
    <button className={`glass-btn glass corazon${item.liked ? " is-on" : ""}`} onClick={() => cambiar({ liked: !item.liked })} aria-pressed={item.liked} title={item.liked ? "Quitar de favoritas" : "Marcar como favorita"} aria-label={item.liked ? "Quitar de favoritas" : "Marcar como favorita"}><Heart on={item.liked} /></button>
  );
  return (
    <Modal title={item.titulo} cabecera={corazon} onClose={onClose} className="diario-modal" actions={<>
      <button className="danger" onClick={borrar}><Trash /> Quitar</button><button onClick={onClose}>Cerrar</button></>}>
      <p className="muted small ficha-meta">{[item.anio || null, item.tmdb_id ? "TMDB" : "A mano"].filter(Boolean).join(" · ")}</p>
      <div className="ficha-cab">
        <div className="ficha-izq">
          <Poster src={item.poster} alt={item.titulo} />
          {(item.estado === "visto" || item.estado === "dejada") && item.visto_en > 0 && (
            <p className="muted small ficha-fecha">
              {item.estado === "dejada" ? "Dejada tras ver el" : item.tipo === "tv" ? "Terminada el" : "Vista el"} {fCorta(item.visto_en)}
              {item.estado === "visto" && <> · <button className="link" onClick={() => setPidiendo("fecha")}>cambiar</button></>}
            </p>
          )}
        </div>
        <div className="estados" role="radiogroup" aria-label="Estado">
          {(["pendiente", "viendo", "visto", "dejada"] as EstadoMedia[]).map((e) => (
            <button key={e} role="radio" aria-checked={item.estado === e} disabled={ocupado} className={`seg${item.estado === e ? " is-on" : ""}`} onClick={() => alEstado(e)}>{TXT_ESTADO[e]}</button>
          ))}
        </div>
      </div>
      {ocupado && <p className="muted small">Marcando los capítulos con su fecha de estreno…</p>}
      {item.sinopsis && <p className="sinopsis">{item.sinopsis}</p>}
      {item.estado === "visto" && (
        <>
          <h3>Tu nota</h3>
          <Estrellas valor={item.nota} onChange={(v) => cambiar({ nota: v })} size={22} />
          <label className="comentario">Tu comentario
            <textarea rows={3} value={comentario} onChange={(e) => setComentario(e.target.value)} onBlur={() => comentario !== item.comentario && cambiar({ comentario })} placeholder="Qué te ha parecido…" />
          </label>
        </>
      )}
      {item.tipo === "tv" && <Progreso item={item} cambiar={cambiar} />}
      {pidiendo && (
        <PedirFecha titulo={pidiendo === "visto" ? `¿Cuándo ${item.tipo === "tv" ? "la terminaste" : "la viste"}?` : "Cambiar la fecha"}
          estreno={pidiendo === "visto" && conCapitulos ? true : f0 > 0}
          estrenoTxt={pidiendo === "visto" && conCapitulos ? "Día de estreno de cada capítulo" : f0 ? `Día de estreno (${fechaTxt(f0)})` : undefined}
          onElegir={elegida} onClose={() => setPidiendo(null)} />
      )}
    </Modal>
  );
}

/** Capítulos vistos por temporada (necesita TMDB para saber cuántos hay). Cada capítulo que marcas pregunta su fecha. */
function Progreso({ item, cambiar }: { item: ItemDiario; cambiar: (b: Partial<ItemDiario>) => void }) {
  const [det, setDet] = useState<DetalleTmdb | null | false>(null);
  const [abierta, setAbierta] = useState<number | null>(null);
  const [caps, setCaps] = useState<CapituloTmdb[]>([]);
  const [fecha, setFecha] = useState<{ titulo: string; claves: { k: string; estreno: number }[] } | null>(null);
  useEffect(() => { if (item.tmdb_id) api.tmdbDetalle("tv", item.tmdb_id).then(setDet, () => setDet(false)); else setDet(false); }, [item.id]);
  useEffect(() => { if (abierta !== null) api.tmdbTemporada(item.tmdb_id, abierta).then(setCaps, () => setCaps([])); }, [abierta]);
  const vistos = new Set(item.eps);
  const guardar = (s: Set<string>, fechas: Record<string, number>, total = item.total_eps) => cambiar({ eps: [...s], eps_fechas: fechas, total_eps: total });
  const marcar = (e: Eleccion) => {
    if (!fecha || !det) return;
    const s = new Set(vistos); const f = { ...item.eps_fechas };
    for (const c of fecha.claves) { s.add(c.k); f[c.k] = e === "estreno" ? c.estreno || hoyMs() : e; }
    setFecha(null);
    guardar(s, f, det.totalEps);
  };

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
                  const completa = hechos >= t.capitulos;
                  if (!completa) { setFecha({ titulo: `¿Cuándo viste la temporada ${t.n}?`, claves: caps.filter((c) => !vistos.has(`${t.n}x${c.n}`)).map((c) => ({ k: `${t.n}x${c.n}`, estreno: estrenoMs(c.fecha) })) }); return; }
                  const s = new Set(vistos); const f = { ...item.eps_fechas };
                  caps.forEach((c) => { s.delete(`${t.n}x${c.n}`); delete f[`${t.n}x${c.n}`]; });
                  guardar(s, f, det.totalEps);
                }}>{hechos >= t.capitulos ? "Desmarcar la temporada" : "Marcar la temporada entera"}</button>
                {caps.map((c) => {
                  const k = `${t.n}x${c.n}`;
                  return (
                    <label key={c.n} className="check">
                      <input type="checkbox" checked={vistos.has(k)} onChange={(e) => {
                        if (e.target.checked) { setFecha({ titulo: `¿Cuándo viste el capítulo ${c.n}?`, claves: [{ k, estreno: estrenoMs(c.fecha) }] }); return; }
                        const s = new Set(vistos); s.delete(k); const f = { ...item.eps_fechas }; delete f[k];
                        guardar(s, f, det.totalEps);
                      }} /> {c.n}. {c.titulo || "Sin título"}
                      {item.eps_fechas[k] ? <span className="muted small"> · {new Date(item.eps_fechas[k]).toLocaleDateString("es-ES", { day: "numeric", month: "short", year: "numeric" })}</span> : null}
                    </label>
                  );
                })}
              </div>
            )}
          </div>
        );
      })}
      {fecha && <PedirFecha titulo={fecha.titulo} estreno={fecha.claves.some((c) => c.estreno > 0)} estrenoTxt={fecha.claves.length === 1 ? `Día de estreno (${fechaTxt(fecha.claves[0].estreno)})` : "Día de estreno de cada capítulo"} onElegir={marcar} onClose={() => setFecha(null)} />}
    </div>
  );
}

// ───────── Calendario de lo visto ─────────
interface Visto { item: ItemDiario; detalle: string }
function vistosPorDia(items: ItemDiario[]): Map<string, Visto[]> {
  const m = new Map<string, Visto[]>();
  const meter = (ms: number, v: Visto) => { if (ms <= 0) return; const k = aInput(ms); (m.get(k) ?? m.set(k, []).get(k)!).push(v); };
  for (const i of items) {
    if (i.tipo === "movie") { if (i.estado === "visto") meter(i.visto_en, { item: i, detalle: "" }); continue; }
    const fechas = Object.entries(i.eps_fechas ?? {});
    for (const [k, ms] of fechas) { const [t, e] = k.split("x"); meter(ms, { item: i, detalle: `T${t}·E${e}` }); }
    if (fechas.length === 0 && i.estado === "visto") meter(i.visto_en, { item: i, detalle: "Serie entera" });
  }
  return m;
}

function Calendario({ items, tipo, onClose, onAbrir }: { items: ItemDiario[]; tipo: TipoMedia; onClose: () => void; onAbrir: (id: number) => void }) {
  const dias = useMemo(() => vistosPorDia(items), [items]);
  const [mes, setMes] = useState(() => { const d = new Date(); return new Date(d.getFullYear(), d.getMonth(), 1); });
  const [dia, setDia] = useState(aInput(Date.now()));
  const mover = (n: number) => setMes((m) => new Date(m.getFullYear(), m.getMonth() + n, 1));
  const primero = (mes.getDay() + 6) % 7; // la semana empieza en lunes
  const total = new Date(mes.getFullYear(), mes.getMonth() + 1, 0).getDate();
  const celdas = [...Array(primero).fill(null), ...Array.from({ length: total }, (_, i) => i + 1)];
  const clave = (d: number) => `${mes.getFullYear()}-${pad(mes.getMonth() + 1)}-${pad(d)}`;
  const delMes = [...dias].filter(([k]) => k.startsWith(`${mes.getFullYear()}-${pad(mes.getMonth() + 1)}`)).reduce((a, [, v]) => a + v.length, 0);
  const seleccion = dias.get(dia) ?? [];
  return (
    <Modal title={`Calendario de ${NOMBRES[tipo].plural.toLowerCase()}`} onClose={onClose} className="diario-modal calendario">
      <div className="cal-cab">
        <button className="glass-btn glass" onClick={() => mover(-1)} aria-label="Mes anterior"><Back /></button>
        <strong>{(t => t.charAt(0).toUpperCase() + t.slice(1))(mes.toLocaleDateString("es-ES", { month: "long", year: "numeric" }))}</strong>
        <button className="glass-btn glass" onClick={() => mover(1)} aria-label="Mes siguiente" style={{ transform: "scaleX(-1)" }}><Back /></button>
      </div>
      <p className="muted small cal-sub">{delMes === 0 ? "Nada visto este mes." : `${delMes} ${delMes === 1 ? "visto" : "vistos"} este mes.`} <button className="link" onClick={() => { const d = new Date(); setMes(new Date(d.getFullYear(), d.getMonth(), 1)); setDia(aInput(Date.now())); }}>Hoy</button></p>
      <div className="cal-rejilla" role="grid">
        {["L", "M", "X", "J", "V", "S", "D"].map((d) => <span key={d} className="cal-dow">{d}</span>)}
        {celdas.map((d, i) => d === null ? <span key={`v${i}`} /> : (
          <button key={d} className={`cal-dia${dias.has(clave(d)) ? " con" : ""}${clave(d) === dia ? " sel" : ""}${clave(d) === aInput(Date.now()) ? " hoy" : ""}`} onClick={() => setDia(clave(d))}
            aria-label={`${d}${dias.has(clave(d)) ? `, ${dias.get(clave(d))!.length} vistos` : ""}`}>
            {d}{dias.has(clave(d)) && <i className="cal-punto">{dias.get(clave(d))!.length > 1 ? dias.get(clave(d))!.length : ""}</i>}
          </button>
        ))}
      </div>
      <h3>{fechaTxt(deInput(dia))}</h3>
      {seleccion.length === 0 ? <p className="muted small">Nada visto ese día.</p> : (
        <ul className="diario-lista">
          {seleccion.map((v, i) => (
            <li key={i}>
              <button className="diario-fila" onClick={() => onAbrir(v.item.id)}>
                <Poster src={v.item.poster} alt={v.item.titulo} />
                <span className="diario-fila-txt"><strong>{v.item.titulo}</strong><span className="muted small">{v.detalle || (v.item.anio ? String(v.item.anio) : "")}</span></span>
                <NotaChip valor={v.item.nota} />
              </button>
            </li>
          ))}
        </ul>
      )}
    </Modal>
  );
}
