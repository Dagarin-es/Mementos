// Series y películas: tu diario (pendiente, viendo, visto), con corazón, fecha de visionado, la nota de 10 estrellas, un comentario y, en las series, los capítulos vistos.
// Se busca en TMDB (títulos y carátulas en español); si no sale, se puede añadir a mano. Nota y comentario solo salen cuando está vista.
import { useEffect, useMemo, useState } from "react";
import { api, type ResultadoLibro, type CapituloInfo, type CapituloTmdb, type DetalleTmdb, type DondeVer, type EstadoMedia, type InfoSerie, type ItemDiario, type ResultadoTmdb, type TipoMedia } from "../api";
import type { PuntoJf } from "../api";
import { Estrellas, NotaChip } from "../notas";
import { Modal, SortMenu, confirmar } from "../ui";
import { Calendar, Grid, Heart, InfoIcon, Plus, Rows, Search, Sync, Trash } from "../icons";
import { CabAcciones } from "../cabecera";
import { Calendario } from "./Calendario";
import type { Orden } from "../orden";
import { notify } from "../App";

const NOMBRES: Record<TipoMedia, { plural: string; uno: string }> = {
  tv: { plural: "Series", uno: "serie" },
  movie: { plural: "Películas", uno: "película" },
  book: { plural: "Libros", uno: "libro" },
};
const ETIQ_LIBRO: Record<string, string> = { viendo: "Leyendo", pendiente: "Quiero", visto: "Leído", dejada: "Dejados" };
type Filtro = EstadoMedia | "todo" | "corazon";
const ESTADOS: { id: Filtro; nombre: string }[] = [
  { id: "todo", nombre: "Todo" }, { id: "viendo", nombre: "Viendo" }, { id: "pendiente", nombre: "Pendiente" }, { id: "visto", nombre: "Visto" }, { id: "dejada", nombre: "Dejadas" }, { id: "corazon", nombre: "" },
];
const TXT_ESTADO: Record<EstadoMedia, string> = { pendiente: "Pendiente", viendo: "Viendo", visto: "Visto", dejada: "Dejada" };
const TXT_LIBRO: Record<EstadoMedia, string> = { pendiente: "Quiero leer", viendo: "Leyendo", visto: "Leído", dejada: "Dejado" };
const txtEstado = (i: { tipo: TipoMedia; estado: EstadoMedia }) => (i.tipo === "book" ? TXT_LIBRO : TXT_ESTADO)[i.estado];
const errorTxt = (e: unknown) => (e instanceof Error ? e.message : String(e));

// ───────── Fechas (siempre a mediodía local, para que ningún huso horario cambie el día) ─────────
const pad = (n: number) => String(n).padStart(2, "0");
export const aInput = (ms: number) => { const d = new Date(ms); return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`; };
export const deInput = (s: string) => new Date(`${s}T12:00:00`).getTime();
const fechaTxt = (ms: number) => new Date(ms).toLocaleDateString("es-ES", { day: "numeric", month: "long", year: "numeric" });
const estrenoMs = (s: string) => (/^\d{4}-\d{2}-\d{2}/.test(s) ? deInput(s.slice(0, 10)) : 0);
const hoyMs = () => deInput(aInput(Date.now()));
const fCorta = (ms: number) => new Date(ms).toLocaleDateString("es-ES", { day: "numeric", month: "short", year: "numeric" });
const ORDENES_DIARIO: Orden[] = ["nuevo", "antiguo", "az", "za"];
const ETIQ_DIARIO: Partial<Record<Orden, string>> = { nuevo: "Vista hace menos primero", antiguo: "Vista hace más primero", az: "Alfabético (A → Z)", za: "Alfabético inverso (Z → A)" };
const urlTmdb = (i: ItemDiario) => `https://www.themoviedb.org/${i.tipo}/${i.tmdb_id}`;
const urlTrakt = (i: ItemDiario) => `https://trakt.tv/search/tmdb/${i.tmdb_id}?id_type=${i.tipo === "tv" ? "show" : "movie"}`;
/** Temporadas de una serie con todos sus capítulos vistos (hace falta saber cuántos tiene cada una, de TMDB). */
const temporadasCompletas = (i: ItemDiario, inf?: InfoSerie): number[] => {
  if (i.tipo !== "tv" || !inf?.capsPorTemporada) return [];
  return Object.entries(inf.capsPorTemporada).filter(([n, c]) => c > 0 && i.eps.filter((k) => k.startsWith(`${n}x`)).length >= c).map(([n]) => Number(n)).sort((a, b) => a - b);
};
/** Última vez que viste algo de ella: el último capítulo con fecha (series) o la fecha de visionado. */
const ultimaVez = (i: ItemDiario) => Math.max(0, i.visto_en || 0, ...Object.values(i.eps_fechas ?? {}), ...(i.revistas ?? []));

export function Diario({ tipo }: { tipo: TipoMedia }) {
  const n = NOMBRES[tipo];
  const [items, setItems] = useState<ItemDiario[] | null>(null);
  const [filtro, setFiltro] = useState<Filtro>("todo");
  const [abierto, setAbierto] = useState<number | null>(null);
  const [anadiendo, setAnadiendo] = useState(false);
  const [calendario, setCalendario] = useState(false);
  const [lista, setLista] = useState(localStorage.getItem("mementos-diario-vista") === "lista");
  const [orden, setOrden] = useState<Orden>(() => { const o = localStorage.getItem(`mementos-diario-orden-${tipo}`) as Orden | null; return o && ORDENES_DIARIO.includes(o) ? o : "nuevo"; });
  const elegirOrden = (o: Orden) => { localStorage.setItem(`mementos-diario-orden-${tipo}`, o); setOrden(o); };

  const [info, setInfo] = useState<Record<number, InfoSerie>>({});
  const [sinc, setSinc] = useState(false);
  const [puntos, setPuntos] = useState<Record<string, PuntoJf>>({});
  // Lo que está a medias en Jellyfin: se vuelve a leer al entrar y al abrir una ficha
  useEffect(() => { if (tipo !== "book") api.jellyfinPuntos().then((p) => { setPuntos(p); if (Object.keys(p).length) cargar(); }, () => {}); }, [tipo, abierto]);
  const puntoDe = (i: ItemDiario) => (i.estado === "dejada" || !i.tmdb_id ? undefined : puntos[`${i.tipo}:${i.tmdb_id}`]);
  const cargar = () => api.diario(tipo).then(setItems, (e) => { notify(errorTxt(e)); setItems([]); });
  useEffect(() => { setItems(null); setFiltro("todo"); setInfo({}); setOrden(((l) => (l && ORDENES_DIARIO.includes(l as Orden) ? l : "nuevo") as Orden)(localStorage.getItem(`mementos-diario-orden-${tipo}`))); cargar(); if (tipo === "tv") api.infoSeries().then(setInfo, () => {}); }, [tipo]);
  // Venir desde la búsqueda o el calendario: abre la ficha de esa serie o película
  useEffect(() => {
    if (!items) return;
    const v = sessionStorage.getItem("abrirDiario");
    if (v && items.some((i) => i.id === Number(v))) { sessionStorage.removeItem("abrirDiario"); setAbierto(Number(v)); }
  }, [items]);
  const sincronizar = async () => {
    if (sinc) return;
    if (tipo === "book") {
      setSinc(true);
      try { const r = await api.calibreImportar(); await cargar(); notify(`Calibre-Web: ${r.nuevos} libros nuevos, ${r.existentes} ya estaban.`); }
      catch (e) { const m = errorTxt(e); notify(m); if (/Falta la direcci/i.test(m)) location.hash = "#/ajustes/libros"; }
      setSinc(false); return;
    }
    // Todo de una vez: Jellyfin, traer de Trakt y subir a Trakt lo que falte. Lo que no está configurado se salta
    const esperar = async <T extends { estado: string }>(p: T, mirar: () => Promise<T>) => {
      while (p.estado === "corriendo") { await new Promise((r) => setTimeout(r, 1500)); p = await mirar(); }
      return p;
    };
    try {
      setSinc(true);
      const [j, t] = await Promise.all([api.jellyfin().catch(() => null), api.trakt().catch(() => null)]);
      const jf = !!j && j.tieneClave && !!j.usuarioId && j.bibliotecas.length > 0;
      if (!jf && !t?.conectado) { setSinc(false); notify("No hay nada que sincronizar: conecta Trakt o Jellyfin en Ajustes."); location.hash = "#/ajustes"; return; }
      const partes: string[] = [];
      if (jf) {
        try {
          const p = await esperar(await api.jellyfinTraer(), api.jellyfinProgreso);
          partes.push(p.estado === "error" ? `Jellyfin: ${p.mensaje}` : `Jellyfin: ${p.nuevos} nuevos y ${p.actualizados} actualizados`);
        } catch (e) { partes.push(`Jellyfin: ${errorTxt(e)}`); }
      }
      if (t?.conectado) {
        try {
          const p = await esperar(await api.traktTraer(), api.traktProgreso);
          if (p.estado === "error") partes.push(`Trakt: ${p.mensaje}`);
          else {
            partes.push(`Trakt: ${p.nuevos} nuevos y ${p.actualizados} actualizados`);
            const s = await esperar(await api.traktSubirTodo(), api.traktSubida);
            partes.push(s.mensaje);
          }
        } catch (e) { partes.push(`Trakt: ${errorTxt(e)}`); }
      }
      await cargar();
      notify(partes.filter(Boolean).join(" · "));
    } catch (e) { notify(errorTxt(e)); }
    setSinc(false);
  };

  // Una serie dejada a medias con temporadas completas sale también en «Visto» (con esas temporadas); en «Pendiente» nunca
  const enVisto = (i: ItemDiario) => i.estado === "visto" || (i.estado === "dejada" && temporadasCompletas(i, info[i.tmdb_id]).length > 0);
  const vistos = useMemo(() => {
    const l = (items ?? []).filter((i) => filtro === "todo" || (filtro === "corazon" ? i.liked : filtro === "visto" ? enVisto(i) : i.estado === filtro));
    const t = (i: ItemDiario) => i.titulo.toLowerCase();
    switch (orden) {
      case "az": return [...l].sort((a, b) => t(a).localeCompare(t(b), "es"));
      case "za": return [...l].sort((a, b) => t(b).localeCompare(t(a), "es"));
      case "antiguo": return [...l].sort((a, b) => (ultimaVez(a) || Infinity) - (ultimaVez(b) || Infinity) || t(a).localeCompare(t(b), "es"));
      default: return [...l].sort((a, b) => ultimaVez(b) - ultimaVez(a) || b.id - a.id);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [items, filtro, orden, info]);
  const actual = items?.find((i) => i.id === abierto) ?? null;
  const reemplazar = (it: ItemDiario) => setItems((l) => (l ?? []).map((x) => (x.id === it.id ? it : x)));
  const cambiarVista = () => { localStorage.setItem("mementos-diario-vista", lista ? "mosaico" : "lista"); setLista(!lista); };
  const sub = (i: ItemDiario) => {
    const c = i.estado === "dejada" && filtro === "visto" ? temporadasCompletas(i, info[i.tmdb_id]) : [];
    return [i.autor || null, i.anio || null, txtEstado(i), c.length ? `${c.length === 1 ? "temporada" : "temporadas"} completa${c.length === 1 ? "" : "s"}: ${c.join(", ")}` : null].filter(Boolean).join(" · ");
  };

  return (
    <div>
      <CabAcciones>
        <button className={`glass-btn glass${sinc ? " girando" : ""}`} onClick={sincronizar} disabled={sinc} title={tipo === "book" ? "Importar de Calibre-Web" : "Sincronizar"} aria-label={tipo === "book" ? "Importar de Calibre-Web" : "Sincronizar"}><Sync /></button>
        <button className="glass-btn glass" onClick={() => setCalendario(true)} title="Calendario" aria-label="Calendario"><Calendar /></button>
        <button className="glass-btn glass" onClick={cambiarVista} title={lista ? "Ver en mosaico" : "Ver en lista"} aria-label={lista ? "Ver en mosaico" : "Ver en lista"}>{lista ? <Grid /> : <Rows />}</button>
        <button className="glass-btn glass pill" onClick={() => setAnadiendo(true)}><Plus /> Añadir</button>
      </CabAcciones>
      <div className="barra-pestanas">
      <nav className="segmented glass" aria-label="Estado">
        {ESTADOS.map((e) => (
          <button key={e.id} className={`seg${filtro === e.id ? " is-on" : ""}`} onClick={() => setFiltro(e.id)} aria-label={e.id === "corazon" ? "Favoritas" : e.nombre} title={e.id === "corazon" ? "Favoritas" : undefined}>
            {e.id === "corazon" ? <Heart on={filtro === "corazon"} size={18} /> : tipo === "book" && ETIQ_LIBRO[e.id] ? ETIQ_LIBRO[e.id] : e.nombre}
          </button>
        ))}
        <a href={`#/buscar/${tipo === "tv" ? "series" : tipo === "book" ? "libros" : "peliculas"}`} className="seg seg-icon" title={`Buscar en ${n.plural.toLowerCase()}`} aria-label={`Buscar en ${n.plural.toLowerCase()}`}><Search /></a>
      </nav>
      <SortMenu opciones={ORDENES_DIARIO} valor={orden} onPick={elegirOrden} etiquetas={ETIQ_DIARIO} />
      </div>
      {items === null ? <p className="muted">Cargando…</p> : vistos.length === 0 ? (
        <div className="empty card">
          <p><strong>{items.length === 0 ? (tipo === "book" ? "Aún no hay ningún libro." : `Aún no hay ninguna ${n.uno}.`) : filtro === "corazon" ? "Aún no has marcado ninguna con el corazón." : "Nada con ese estado."}</strong></p>
          <p className="muted">{tipo === "book" ? "Pulsa «Añadir» para buscar un libro, o la flecha para importar de Calibre-Web." : "Pulsa «Añadir» para buscarla en TMDB o apuntarla a mano."}</p>
        </div>
      ) : lista ? (
        <ul className="diario-lista">
          {vistos.map((i) => (
            <li key={i.id}>
              <button className="diario-fila" onClick={() => setAbierto(i.id)}>
                <Poster src={i.poster} alt={i.titulo} />
                <span className="diario-fila-txt"><strong>{i.titulo}</strong><span className="muted small">{sub(i)}</span><PuntoVa p={puntoDe(i)} /></span>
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
              <PuntoVa p={puntoDe(i)} />
              <NotaChip valor={i.nota} />
            </button>
          ))}
        </div>
      )}
      {anadiendo && tipo === "book" && <AnadirLibro onClose={() => setAnadiendo(false)} onHecho={(it) => { setAnadiendo(false); cargar().then(() => setAbierto(it.id)); }} />}
      {anadiendo && tipo !== "book" && <Anadir tipo={tipo} onClose={() => setAnadiendo(false)} onHecho={(it) => { setAnadiendo(false); cargar().then(() => setAbierto(it.id)); }} />}
      {calendario && <Calendario tipoInicial={tipo} onClose={() => setCalendario(false)} onAbrir={(it) => {
        setCalendario(false);
        if (it.tipo === tipo) setAbierto(it.id); else { try { sessionStorage.setItem("abrirDiario", String(it.id)); } catch { /* sin almacenamiento */ } location.hash = it.tipo === "tv" ? "#/series" : it.tipo === "book" ? "#/libros" : "#/peliculas"; }
      }} />}
      {actual && <Ficha item={actual} onClose={() => setAbierto(null)} onCambio={reemplazar} onBorrado={() => { setAbierto(null); cargar(); }} punto={puntoDe(actual)} />}
    </div>
  );
}

/** Parte derecha de cada fila de la lista: temporadas, capítulos, última vez, próxima emisión, nota y corazón. */
const reloj = (s: number) => { const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = String(s % 60).padStart(2, "0"); return h ? `${h}:${String(m).padStart(2, "0")}:${x}` : `${m}:${x}`; };
/** «T2 E5 · vas por 23:10 de 45:00», con barra. */
function PuntoVa({ p }: { p?: PuntoJf }) {
  if (!p) return null;
  const [t, e] = p.ep.split("x");
  return (
    <span className="punto-jf small">
      <span>{p.ep ? `T${t} E${e} · ` : ""}vas por {reloj(p.pos)} de {reloj(p.dur)}</span>
      <span className="punto-barra" aria-hidden="true"><i style={{ width: `${Math.min(100, (p.pos / p.dur) * 100)}%` }} /></span>
    </span>
  );
}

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

// ───────── Dónde verla (TMDB, datos de JustWatch) ─────────
function DondeVerBox({ tipo, tmdbId }: { tipo: TipoMedia; tmdbId: number }) {
  const [d, setD] = useState<DondeVer | null | false>(null);
  useEffect(() => { setD(null); if (tmdbId > 0) api.dondeVer(tipo, tmdbId).then(setD, () => setD(false)); else setD(false); }, [tipo, tmdbId]);
  if (d === null) return <p className="muted small">Buscando dónde verla…</p>;
  if (d === false) return null;
  const grupo = (titulo: string, l: DondeVer["suscripcion"]) => l.length === 0 ? null : (
    <div className="donde-grupo"><span className="muted small">{titulo}</span>
      <span className="donde-logos">{l.map((p) => <span key={p.nombre} className="donde-plat" title={p.nombre}>{p.logo ? <img src={p.logo} alt={p.nombre} /> : p.nombre}</span>)}</span></div>
  );
  const vacio = d.suscripcion.length + d.alquiler.length + d.compra.length === 0;
  return (
    <div className="donde-ver">
      <h3>Dónde verla <span className="muted small">(España)</span></h3>
      {vacio ? <p className="muted small">No consta en ninguna plataforma.</p> : <>{grupo("Incluida en", d.suscripcion)}{grupo("Alquiler", d.alquiler)}{grupo("Compra", d.compra)}</>}
      <p className="muted small">Datos de JustWatch{d.link ? <> · <a href={d.link} target="_blank" rel="noreferrer">ver en TMDB</a></> : ""}</p>
    </div>
  );
}

/** Ficha de una temporada (TMDB): carátula, estreno, sinopsis y progreso. */
function TemporadaModal({ serieId, n, poster, hechos, total, completa, onToggle, onClose }: { serieId: number; n: number; poster: string | null; hechos: number; total: number; completa: boolean; onToggle: () => void; onClose: () => void }) {
  const [i, setI] = useState<{ nombre: string; sinopsis: string; fecha: string; poster: string | null; capitulos: number } | null | false>(null);
  useEffect(() => { api.tmdbTemporadaInfo(serieId, n).then(setI, () => setI(false)); }, [serieId, n]);
  return (
    <Modal title={`Temporada ${n}`} onClose={onClose} className="diario-modal" actions={<button onClick={onClose}>Cerrar</button>}>
      <div className="capitulo-info">
        {(i ? i.poster : null) || poster ? <img className="capitulo-still" src={(i ? i.poster : null) || poster || undefined} alt="" style={{ maxWidth: 160 }} /> : null}
        {i && i.nombre && <p><strong>{i.nombre}</strong></p>}
        <p className="muted small">{[i && i.fecha ? `Estreno ${fechaTxt(estrenoMs(i.fecha))}` : null, `${total} capítulos`, `Vistos ${hechos}/${total}`].filter(Boolean).join(" · ")}</p>
        <p className="sinopsis">{i === null ? "Cargando…" : i === false ? "No se ha podido leer la temporada." : i.sinopsis || "TMDB no tiene sinopsis de esta temporada en español."}</p>
        <button className="glass-btn glass pill" onClick={onToggle}>{completa ? "Desmarcar la temporada" : "Marcar la temporada entera"}</button>
      </div>
    </Modal>
  );
}

/** Ventana emergente con la información de un capítulo (TMDB). */
function CapituloModal({ serieId, t, e, visto, onClose }: { serieId: number; t: number; e: number; visto?: number; onClose: () => void }) {
  const [c, setC] = useState<CapituloInfo | null | false>(null);
  useEffect(() => { api.capitulo(serieId, t, e).then(setC, () => setC(false)); }, [serieId, t, e]);
  return (
    <Modal title={c ? `${e}. ${c.titulo || "Sin título"}` : `Temporada ${t} · capítulo ${e}`} onClose={onClose} className="diario-modal" actions={<button onClick={onClose}>Cerrar</button>}>
      {c === null && <p className="muted">Cargando…</p>}
      {c === false && <p className="muted">No se ha podido leer este capítulo en TMDB.</p>}
      {c && (
        <div className="capitulo-info">
          {c.imagen && <img className="capitulo-still" src={c.imagen} alt="" />}
          <p className="muted small">{[`Temporada ${c.t} · capítulo ${c.e}`, c.fecha ? `Emitido el ${fechaTxt(estrenoMs(c.fecha))}` : null, c.duracion ? `${c.duracion} min` : null, c.nota ? `Nota en TMDB: ${c.nota}` : null].filter(Boolean).join(" · ")}</p>
          {visto ? <p><strong>Visto el {fechaTxt(visto)}</strong></p> : null}
          <p className="sinopsis">{c.sinopsis || "TMDB no tiene sinopsis de este capítulo en español."}</p>
        </div>
      )}
    </Modal>
  );
}

// ───────── Añadir: buscar en TMDB o a mano ─────────
export function Anadir({ tipo, onClose, onHecho }: { tipo: TipoMedia; onClose: () => void; onHecho: (i: ItemDiario) => void }) {
  const n = NOMBRES[tipo];
  const [clave, setClave] = useState<boolean | null>(null);
  const [q, setQ] = useState("");
  const [res, setRes] = useState<ResultadoTmdb[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [mano, setMano] = useState(false);
  const [titulo, setTitulo] = useState("");
  const [anio, setAnio] = useState("");
  const [busy, setBusy] = useState(false);
  const [previa, setPrevia] = useState<ResultadoTmdb | null>(null);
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
      {clave && !mano && previa && (
        <div className="previa">
          <div className="ficha-cab"><div className="ficha-izq"><Poster src={previa.poster} alt={previa.titulo} /></div>
            <div><h3>{previa.titulo}{previa.anio ? ` (${previa.anio})` : ""}</h3>{previa.estreno && <p className="muted small">Estreno: {fechaTxt(estrenoMs(previa.estreno))}</p>}</div></div>
          {previa.sinopsis && <p className="sinopsis">{previa.sinopsis}</p>}
          <DondeVerBox tipo={tipo} tmdbId={previa.tmdbId} />
          <div className="row-actions">
            <button className="primary pill-strong" onClick={() => elegir(previa)} disabled={busy}>Añadir como pendiente</button>
            <button className="glass-btn glass pill" onClick={() => setPrevia(null)}>Volver</button>
          </div>
        </div>
      )}
      {clave && !mano && !previa && (
        <>
          <form className="buscar-form" onSubmit={(e) => { e.preventDefault(); buscar(); }}>
            <input autoFocus value={q} onChange={(e) => setQ(e.target.value)} placeholder={`Título de la ${n.uno}`} />
            <button className="glass-btn glass pill" disabled={busy}><Search /> Buscar</button>
          </form>
          {res && res.length === 0 && <p className="muted">No hay resultados.</p>}
          <ul className="resultados">
            {(res ?? []).map((r) => (
              <li key={r.tmdbId}>
                <button className="resultado" onClick={() => setPrevia(r)} disabled={busy}>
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
      {clave && !previa && <button className="link" onClick={() => setMano(!mano)}>{mano ? "Volver a buscar en TMDB" : "No sale: añadir a mano"}</button>}
      {error && <p className="error">{error}</p>}
    </Modal>
  );
}

// ───────── Preguntar la fecha: estreno, hoy u otra ─────────
type Eleccion = "estreno" | "sin" | number;
function PedirFecha({ titulo, estreno, estrenoTxt, sinFecha, onElegir, onClose }: { titulo: string; estreno?: boolean; sinFecha?: boolean; estrenoTxt?: string; onElegir: (e: Eleccion) => void; onClose: () => void }) {
  const [otra, setOtra] = useState(aInput(Date.now()));
  return (
    <Modal title={titulo} onClose={onClose} className="fecha-modal">
      <div className="fecha-opciones">
        {estreno && <button className="glass-btn glass pill" onClick={() => onElegir("estreno")}>{estrenoTxt ?? "Día de estreno"}</button>}
        <button className="glass-btn glass pill" onClick={() => onElegir(hoyMs())}>Hoy</button>
        {sinFecha && <button className="glass-btn glass pill" onClick={() => onElegir("sin")}>No me acuerdo (sin fecha)</button>}
        <div className="fecha-otra">
          <input type="date" value={otra} max={aInput(Date.now() + 86_400_000)} onChange={(e) => setOtra(e.target.value)} aria-label="Otra fecha" />
          <button className="primary pill-strong" disabled={!otra} onClick={() => onElegir(deInput(otra))}>Esa fecha</button>
        </div>
      </div>
    </Modal>
  );
}

// ───────── Ficha ─────────
function Ficha({ item, onClose, onCambio, onBorrado, punto }: { punto?: PuntoJf; item: ItemDiario; onClose: () => void; onCambio: (i: ItemDiario) => void; onBorrado: () => void }) {
  const [comentario, setComentario] = useState(item.comentario);
  const [pidiendo, setPidiendo] = useState<"visto" | "fecha" | "revisto" | null>(null);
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
          eps.add(k); if (!f[k]) f[k] = e === "estreno" ? est || hoy : e === "sin" ? hoy : e;
        }
      }
      await cambiar({ estado: "viendo", eps: [...eps], eps_fechas: f, total_eps: det.totalEps });
      if (sinEmitir) notify(`Hay ${sinEmitir} capítulos sin emitir: la serie sigue en «Viendo».`);
    } catch (err) {
      notify(`No se han podido leer los capítulos (${errorTxt(err)}). Se marca como vista con una sola fecha.`);
      await cambiar({ estado: "visto", visto_en: e === "estreno" ? f0 || hoyMs() : e === "sin" ? hoyMs() : e });
    }
    setOcupado(false);
  };
  const elegida = (e: Eleccion) => {
    const modo = pidiendo; setPidiendo(null);
    if (modo === "visto" && conCapitulos) { marcarSerieEntera(e); return; }
    const ms = e === "estreno" ? f0 : e === "sin" ? 0 : e;
    cambiar(modo === "visto" ? { estado: "visto", visto_en: ms } : { visto_en: ms });
  };
  /** Una película apuntada sin día de estreno (a mano o desde Trakt) lo pide a TMDB antes de preguntar la fecha. */
  const alEstado = async (e: EstadoMedia) => {
    if (e === item.estado) return;
    if (e !== "visto") { cambiar({ estado: e }); return; }
    if (item.tipo === "movie" && item.tmdb_id > 0 && !item.estreno) {
      setOcupado(true);
      try { const d = await api.tmdbDetalle("movie", item.tmdb_id); if (d.estreno) await cambiar({ estreno: d.estreno }); } catch { /* sin estreno: solo hoy u otra fecha */ }
      setOcupado(false);
    }
    setPidiendo("visto");
  };
  const volverAVer = (e: Eleccion) => { setPidiendo(null); const ms = e === "estreno" || e === "sin" ? hoyMs() : e; cambiar({ revistas: [...(item.revistas ?? []), ms] }); };
  const quitarRevista = (ms: number) => cambiar({ revistas: (item.revistas ?? []).filter((x) => x !== ms) });
  const corazon = (
    <button className={`glass-btn glass corazon${item.liked ? " is-on" : ""}`} onClick={() => cambiar({ liked: !item.liked })} aria-pressed={item.liked} title={item.liked ? "Quitar de favoritas" : "Marcar como favorita"} aria-label={item.liked ? "Quitar de favoritas" : "Marcar como favorita"}><Heart on={item.liked} /></button>
  );
  return (
    <Modal title={item.titulo} cabecera={corazon} onClose={onClose} className="diario-modal" actions={<>
      <button className="danger" onClick={borrar}><Trash /> Quitar</button><button onClick={onClose}>Cerrar</button></>}>
      <p className="muted small ficha-meta">{[item.autor || null, item.anio || null, item.tipo === "book" ? ((item.ext_id ?? "").startsWith("calibre:") ? "Calibre-Web" : item.ext_id ? null : "A mano") : item.tmdb_id ? "TMDB" : "A mano"].filter(Boolean).join(" · ")}</p>
      <div className="ficha-cab">
        <div className="ficha-izq">
          <Poster src={item.poster} alt={item.titulo} />
          {(item.estado === "visto" || item.estado === "dejada") && item.visto_en > 0 && (
            <p className="muted small ficha-fecha">
              {item.estado === "dejada" ? (item.tipo === "book" ? "Dejado el" : "Dejada tras ver el") : item.tipo === "book" ? "Leído el" : item.tipo === "tv" ? "Terminada el" : "Vista el"} {fCorta(item.visto_en)}
              {item.estado === "visto" && <> · <button className="link" onClick={() => setPidiendo("fecha")}>cambiar</button></>}
            </p>
          )}
          {item.tipo === "book" && item.estado === "visto" && !(item.visto_en > 0) && <p className="muted small ficha-fecha">Sin fecha · <button className="link" onClick={() => setPidiendo("fecha")}>poner</button></p>}
        </div>
        <div className="estados" role="radiogroup" aria-label="Estado">
          {(["pendiente", "viendo", "visto", "dejada"] as EstadoMedia[]).map((e) => (
            <button key={e} role="radio" aria-checked={item.estado === e} disabled={ocupado} className={`seg${item.estado === e ? " is-on" : ""}`} onClick={() => alEstado(e)}>{(item.tipo === "book" ? TXT_LIBRO : TXT_ESTADO)[e]}</button>
          ))}
        </div>
      </div>
      {ocupado && <p className="muted small">Marcando los capítulos con su fecha de estreno…</p>}
      <PuntoVa p={punto} />
      {item.sinopsis && <p className="sinopsis">{item.sinopsis}</p>}
      {item.tmdb_id > 0 && (
        <p className="enlaces-ext">
          <a className="glass-btn glass pill" href={urlTmdb(item)} target="_blank" rel="noreferrer">Ver en TMDB</a>
          <a className="glass-btn glass pill" href={urlTrakt(item)} target="_blank" rel="noreferrer">Ver en Trakt</a>
        </p>
      )}
      {item.tmdb_id > 0 && item.estado !== "visto" && <DondeVerBox tipo={item.tipo} tmdbId={item.tmdb_id} />}
      {item.estado === "visto" && (
        <>
          <h3>Tu nota{item.nota > 0 ? ` (${item.nota})` : ""}</h3>
          <Estrellas valor={item.nota} onChange={(v) => cambiar({ nota: v })} size={22} texto={false} />
        </>
      )}
      {(item.estado === "visto" || item.estado === "dejada") && (
        <>
          <label className="comentario">Tu comentario
            <textarea rows={3} value={comentario} onChange={(e) => setComentario(e.target.value)} onBlur={() => comentario !== item.comentario && cambiar({ comentario })} placeholder="Qué te ha parecido…" />
          </label>
        </>
      )}
      {item.estado === "visto" && (
        <div className="revisionados">
          <h3>{item.tipo === "book" ? "Volver a leer" : "Volver a ver"}</h3>
          {(item.revistas ?? []).length === 0 ? <p className="muted small">Si la vuelves a ver, apunta cuándo: la fecha anterior se conserva.</p> : (
            <ul className="revistas">{(item.revistas ?? []).map((ms) => (
              <li key={ms}><span>{item.tipo === "book" ? "Releído" : "Visto otra vez"} el {fechaTxt(ms)}</span><button className="icon" title="Quitar esa fecha" aria-label="Quitar esa fecha" onClick={() => quitarRevista(ms)}><Trash /></button></li>
            ))}</ul>
          )}
          <button className="glass-btn glass pill" onClick={() => setPidiendo("revisto")}><Plus /> {item.tipo === "book" ? "Lo he vuelto a leer" : "La he vuelto a ver"}</button>
        </div>
      )}
      {item.tipo === "tv" && <Progreso item={item} cambiar={cambiar} />}
      {pidiendo && (
        <PedirFecha sinFecha={item.tipo === "book" && pidiendo !== "revisto"} titulo={pidiendo === "revisto" ? (item.tipo === "book" ? "¿Cuándo lo has vuelto a leer?" : "¿Cuándo la has vuelto a ver?") : pidiendo === "visto" ? (item.tipo === "book" ? "¿Cuándo lo terminaste?" : `¿Cuándo ${item.tipo === "tv" ? "la terminaste" : "la viste"}?`) : "Cambiar la fecha"}
          estreno={pidiendo === "revisto" ? false : pidiendo === "visto" && conCapitulos ? true : f0 > 0}
          estrenoTxt={pidiendo === "visto" && conCapitulos ? "Día de estreno de cada capítulo" : f0 ? `Día de estreno (${fechaTxt(f0)})` : undefined}
          onElegir={pidiendo === "revisto" ? volverAVer : elegida} onClose={() => setPidiendo(null)} />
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
  const [cap, setCap] = useState<{ t: number; e: number } | null>(null);
  const [tempFicha, setTempFicha] = useState<number | null>(null);
  useEffect(() => { if (item.tmdb_id) api.tmdbDetalle("tv", item.tmdb_id).then(setDet, () => setDet(false)); else setDet(false); }, [item.id]);
  useEffect(() => { if (abierta !== null) api.tmdbTemporada(item.tmdb_id, abierta).then(setCaps, () => setCaps([])); }, [abierta]);
  const vistos = new Set(item.eps);
  const guardar = (s: Set<string>, fechas: Record<string, number>, total = item.total_eps) => cambiar({ eps: [...s], eps_fechas: fechas, total_eps: total });
  const marcar = (e: Eleccion) => {
    if (!fecha || !det) return;
    const s = new Set(vistos); const f = { ...item.eps_fechas };
    for (const c of fecha.claves) { s.add(c.k); f[c.k] = e === "estreno" ? c.estreno || hoyMs() : e === "sin" ? hoyMs() : e; }
    setFecha(null);
    guardar(s, f, det.totalEps);
  };

  const alternarTemporada = (n: number, total: number) => {
    const hechos = [...vistos].filter((k) => k.startsWith(`${n}x`)).length;
    if (hechos < total) { setFecha({ titulo: `¿Cuándo viste la temporada ${n}?`, claves: caps.filter((c) => !vistos.has(`${n}x${c.n}`)).map((c) => ({ k: `${n}x${c.n}`, estreno: estrenoMs(c.fecha) })) }); return; }
    const s = new Set(vistos); const f = { ...item.eps_fechas };
    caps.forEach((c) => { s.delete(`${n}x${c.n}`); delete f[`${n}x${c.n}`]; });
    guardar(s, f, det ? det.totalEps : item.total_eps);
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
            <div className="temporada-cab-fila">
              <button className="temporada-cab" onClick={() => { setTempFicha(t.n); setAbierta(t.n); }} title="Ver la ficha de la temporada">
                <img className="temporada-poster" src={t.poster || item.poster || undefined} alt="" loading="lazy" /><span>Temporada {t.n}</span><span className="muted small">{hechos}/{t.capitulos}</span>
              </button>
              <button className="icon" onClick={() => setAbierta(abierta === t.n ? null : t.n)} title={abierta === t.n ? "Cerrar los capítulos" : "Ver los capítulos"} aria-label="Capítulos de la temporada">{abierta === t.n ? "▴" : "▾"}</button>
            </div>
            {abierta === t.n && (
              <div className="temporada-caps">
                <button className="link" onClick={() => alternarTemporada(t.n, t.capitulos)}>{hechos >= t.capitulos ? "Desmarcar la temporada" : "Marcar la temporada entera"}</button>
                {caps.map((c) => {
                  const k = `${t.n}x${c.n}`;
                  return (
                    <div key={c.n} className="check cap-fila">
                      <input type="checkbox" aria-label={`Capítulo ${c.n} visto`} checked={vistos.has(k)} onChange={(e) => {
                        if (e.target.checked) { setFecha({ titulo: `¿Cuándo viste el capítulo ${c.n}?`, claves: [{ k, estreno: estrenoMs(c.fecha) }] }); return; }
                        const s = new Set(vistos); s.delete(k); const f = { ...item.eps_fechas }; delete f[k];
                        guardar(s, f, det.totalEps);
                      }} />
                      <button className="link cap-titulo" onClick={() => setCap({ t: t.n, e: c.n })} title="Ver información del capítulo">{c.n}. {c.titulo || "Sin título"} <InfoIcon /></button>
                      {item.eps_fechas[k] ? <span className="muted small"> · {new Date(item.eps_fechas[k]).toLocaleDateString("es-ES", { day: "numeric", month: "short", year: "numeric" })}</span> : null}
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        );
      })}
      {tempFicha !== null && (() => { const t = (det.temporadas ?? []).find((x) => x.n === tempFicha); if (!t) return null; const h = [...vistos].filter((k) => k.startsWith(`${t.n}x`)).length;
        return <TemporadaModal serieId={item.tmdb_id} n={t.n} poster={t.poster || item.poster || null} hechos={h} total={t.capitulos} completa={h >= t.capitulos} onToggle={() => alternarTemporada(t.n, t.capitulos)} onClose={() => setTempFicha(null)} />; })()}
      {cap && <CapituloModal serieId={item.tmdb_id} t={cap.t} e={cap.e} visto={item.eps_fechas[`${cap.t}x${cap.e}`]} onClose={() => setCap(null)} />}
      {fecha && <PedirFecha titulo={fecha.titulo} estreno={fecha.claves.some((c) => c.estreno > 0)} estrenoTxt={fecha.claves.length === 1 ? `Día de estreno (${fechaTxt(fecha.claves[0].estreno)})` : "Día de estreno de cada capítulo"} onElegir={marcar} onClose={() => setFecha(null)} />}
    </div>
  );
}

// ───────── Añadir un libro: Google Books (castellano) con Open Library de apoyo, o a mano ─────────
export function AnadirLibro({ onClose, onHecho }: { onClose: () => void; onHecho: (i: ItemDiario) => void }) {
  const [q, setQ] = useState("");
  const [res, setRes] = useState<ResultadoLibro[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [mano, setMano] = useState(false);
  const [titulo, setTitulo] = useState(""); const [autor, setAutor] = useState(""); const [anio, setAnio] = useState("");
  const [busy, setBusy] = useState(false);
  const [previa, setPrevia] = useState<ResultadoLibro | null>(null);
  const buscar = async () => {
    if (!q.trim()) return;
    setBusy(true); setError(null);
    try { const r = await api.librosBuscar(q); setRes(r.resultados); if (r.aviso) setError(r.aviso); } catch (e) { setError(errorTxt(e)); }
    setBusy(false);
  };
  const elegir = async (r: ResultadoLibro) => {
    setBusy(true);
    try { onHecho(await api.diarioNuevo({ tipo: "book", titulo: r.titulo, autor: r.autor, anio: r.anio, poster: r.poster, sinopsis: r.sinopsis, ext_id: r.extId })); } catch (e) { setError(errorTxt(e)); setBusy(false); }
  };
  const aMano = async () => {
    if (!titulo.trim()) return;
    setBusy(true);
    try { onHecho(await api.diarioNuevo({ tipo: "book", titulo: titulo.trim(), autor: autor.trim(), anio: parseInt(anio, 10) || 0 })); } catch (e) { setError(errorTxt(e)); setBusy(false); }
  };
  return (
    <Modal title="Añadir libro" onClose={onClose} className="diario-modal">
      {!mano && previa && (
        <div className="previa">
          <div className="ficha-cab"><div className="ficha-izq"><Poster src={previa.poster} alt={previa.titulo} /></div>
            <div><h3>{previa.titulo}</h3><p className="muted small">{[previa.autor, previa.anio || null, previa.paginas ? `${previa.paginas} págs.` : null].filter(Boolean).join(" · ")}</p></div></div>
          {previa.sinopsis && <p className="sinopsis">{previa.sinopsis}</p>}
          <div className="row-actions">
            <button className="primary pill-strong" onClick={() => elegir(previa)} disabled={busy}>Añadir como «Quiero leer»</button>
            <button className="glass-btn glass pill" onClick={() => setPrevia(null)}>Volver</button>
          </div>
        </div>
      )}
      {!mano && !previa && (
        <>
          <form className="buscar-form" onSubmit={(e) => { e.preventDefault(); buscar(); }}>
            <input autoFocus value={q} onChange={(e) => setQ(e.target.value)} placeholder="Título o autor" />
            <button className="glass-btn glass pill" disabled={busy}><Search /> Buscar</button>
          </form>
          {res && res.length === 0 && <p className="muted">No hay resultados.</p>}
          <ul className="resultados">
            {(res ?? []).map((r, k) => (
              <li key={r.extId + k}>
                <button className="resultado" onClick={() => setPrevia(r)} disabled={busy}>
                  <Poster src={r.poster} alt={r.titulo} />
                  <span><strong>{r.titulo}</strong><br /><span className="muted small">{[r.autor, r.anio || null].filter(Boolean).join(" · ")}</span></span>
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
      {mano && (
        <div className="mano">
          <label>Título<input value={titulo} onChange={(e) => setTitulo(e.target.value)} /></label>
          <label>Autor<input value={autor} onChange={(e) => setAutor(e.target.value)} /></label>
          <label>Año<input value={anio} inputMode="numeric" onChange={(e) => setAnio(e.target.value)} /></label>
          <button className="primary pill-strong" onClick={aMano} disabled={busy || !titulo.trim()}>Añadir a mano</button>
        </div>
      )}
      {!previa && <button className="link" onClick={() => setMano(!mano)}>{mano ? "Volver a buscar" : "No sale: añadir a mano"}</button>}
      {error && <p className="error">{error}</p>}
    </Modal>
  );
}
