// Búsqueda global: en lo tuyo (podcasts y episodios, música, series y películas del diario) a la vez o por ámbitos.
// Cada sección tiene su lupa, que abre esta pantalla ya con su ámbito.
import { useEffect, useMemo, useState } from "react";
import { api, type ItemDiario, type ResultadoDisco, type ResultadoLibro, type ResultadoTmdb } from "../api";
import { notify } from "../App";
import { Cover } from "../ui";
import { playSongs, caratulaUrl } from "../player";
import { Search } from "../icons";
import type { Cancion } from "../api";

const AMBITOS = [["todo", "Todo"], ["podcasts", "Podcasts"], ["musica", "Música"], ["series", "Series"], ["peliculas", "Películas"], ["libros", "Libros"]] as const;
type Ambito = (typeof AMBITOS)[number][0];
const arr = <T,>(x: T | T[] | undefined): T[] => (x === undefined ? [] : Array.isArray(x) ? x : [x]);

interface Res {
  podcasts: { id: number; title: string; image_url: string | null }[];
  episodios: { id: number; podcast_id: number; title: string; podcast: string; image_url: string | null }[];
  canciones: Cancion[];
  albumes: { id: string; nombre: string; artista: string; caratula: string | null }[];
  listas: { id: string; nombre: string; canciones: number }[];
  diario: ItemDiario[];
}
const vacio: Res = { podcasts: [], episodios: [], canciones: [], albumes: [], listas: [], diario: [] };

export function BuscarPage({ ambito: a }: { ambito?: string }) {
  const ambito: Ambito = (AMBITOS.map((x) => x[0]) as string[]).includes(a ?? "") ? (a as Ambito) : "todo";
  const [q, setQ] = useState("");
  const [res, setRes] = useState<Res | null>(null);
  const [cargando, setCargando] = useState(false);
  const [diario, setDiario] = useState<ItemDiario[] | null>(null);
  const [fuera, setFuera] = useState(false);
  useEffect(() => { if (ambito === "todo" || ambito === "series" || ambito === "peliculas" || ambito === "libros") api.diarioTodo().then(setDiario, () => setDiario([])); }, [ambito]);

  useEffect(() => {
    const t = q.trim();
    if (t.length < 2) { setRes(null); return; }
    let vivo = true;
    setCargando(true);
    const id = setTimeout(async () => {
      const r: Res = { ...vacio };
      const quiere = (x: Ambito) => ambito === "todo" || ambito === x;
      await Promise.all([
        quiere("podcasts") ? api.buscarLocal(t).then((l) => { r.podcasts = l.podcasts; r.episodios = l.episodios; }, () => {}) : null,
        quiere("musica") ? api.sub("search3", { query: t, artistCount: 0, albumCount: 8, songCount: 15 }).then((x) => {
          const s = x.searchResult3 ?? {};
          r.canciones = arr<any>(s.song).map((c) => ({ id: String(c.id), titulo: String(c.title ?? ""), artista: String(c.artist ?? ""), album: String(c.album ?? ""), albumId: c.albumId ? String(c.albumId) : null, pista: Number(c.track ?? 0), anio: Number(c.year ?? 0), segundos: Number(c.duration ?? 0), caratula: c.coverArt ? String(c.coverArt) : null }));
          r.albumes = arr<any>(s.album).map((b) => ({ id: String(b.id), nombre: String(b.name ?? b.title ?? ""), artista: String(b.artist ?? ""), caratula: b.coverArt ? String(b.coverArt) : null }));
        }, () => {}) : null,
        quiere("musica") ? api.sub("getPlaylists").then((x) => {
          r.listas = arr<any>(x.playlists?.playlist).map((l) => ({ id: String(l.id), nombre: String(l.name ?? ""), canciones: Number(l.songCount ?? 0) })).filter((l) => l.nombre.toLowerCase().includes(t.toLowerCase()));
        }, () => {}) : null,
      ]);
      if (vivo) { setRes(r); setCargando(false); }
    }, 300);
    return () => { vivo = false; clearTimeout(id); };
  }, [q, ambito]);

  const enDiario = useMemo(() => {
    const t = q.trim().toLowerCase();
    if (t.length < 2 || !diario) return [];
    return diario.filter((i) => i.titulo.toLowerCase().includes(t) && (ambito === "todo" || (ambito === "series" ? i.tipo === "tv" : ambito === "peliculas" ? i.tipo === "movie" : ambito === "libros" ? i.tipo === "book" : false)));
  }, [q, diario, ambito]);
  const abrirDiario = (i: ItemDiario) => { try { sessionStorage.setItem("abrirDiario", String(i.id)); } catch { /* sin almacenamiento */ } location.hash = i.tipo === "tv" ? "#/series" : i.tipo === "book" ? "#/libros" : "#/peliculas"; };
  const hay = res && (res.podcasts.length + res.episodios.length + res.canciones.length + res.albumes.length + res.listas.length) + enDiario.length > 0;

  return (
    <div className="buscar">
      <nav className="segmented glass" aria-label="Dónde buscar">
        {AMBITOS.map(([id, n]) => <a key={id} href={`#/buscar${id === "todo" ? "" : `/${id}`}`} className={`seg${ambito === id ? " is-on" : ""}`} aria-current={ambito === id ? "page" : undefined}>{n}</a>)}
      </nav>
      {ambito !== "podcasts" && (
        <nav className="segmented glass" aria-label="Mi contenido o fuera">
          <button className={`seg${!fuera ? " is-on" : ""}`} onClick={() => setFuera(false)}>Mi contenido</button>
          <button className={`seg${fuera ? " is-on" : ""}`} onClick={() => setFuera(true)}>Fuera</button>
        </nav>
      )}
      <div className="buscar-form">
        <input autoFocus value={q} onChange={(e) => setQ(e.target.value)} placeholder={ambito === "todo" ? "Buscar en podcasts, música, series y películas" : `Buscar en ${AMBITOS.find((x) => x[0] === ambito)![1].toLowerCase()}`} aria-label="Buscar" />
        <span className="muted"><Search /></span>
      </div>
      {fuera && ambito !== "podcasts" ? <Fuera q={q.trim()} ambito={ambito} /> : q.trim().length < 2 ? <p className="muted">Escribe al menos dos letras.</p> : cargando && !res ? <p className="muted">Buscando…</p> : !hay ? <p className="muted">No hay nada con «{q.trim()}».</p> : (
        <>
          {res!.podcasts.length > 0 && <Grupo titulo="Podcasts">{res!.podcasts.map((p) => (
            <li key={p.id}><a className="diario-fila" href={`#/podcast/${p.id}`}><Cover src={p.image_url} alt={p.title} size={48} /><span className="diario-fila-txt"><strong>{p.title}</strong></span></a></li>))}</Grupo>}
          {res!.episodios.length > 0 && <Grupo titulo="Episodios">{res!.episodios.map((e) => (
            <li key={e.id}><a className="diario-fila" href={`#/podcast/${e.podcast_id}`}><Cover src={e.image_url} alt={e.title} size={48} /><span className="diario-fila-txt"><strong>{e.title}</strong><span className="muted small">{e.podcast}</span></span></a></li>))}</Grupo>}
          {res!.listas.length > 0 && <Grupo titulo="Playlists">{res!.listas.map((l) => (
            <li key={l.id}><a className="diario-fila" href={`#/musica/lista/${l.id}`}><span className="diario-fila-txt"><strong>{l.nombre}</strong><span className="muted small">{l.canciones === 1 ? "1 canción" : `${l.canciones} canciones`}</span></span></a></li>))}</Grupo>}
          {res!.albumes.length > 0 && <Grupo titulo="Álbumes">{res!.albumes.map((b) => (
            <li key={b.id}><a className="diario-fila" href={`#/musica/album/${b.id}`}><Cover src={caratulaUrl(b.caratula, 120)} alt={b.nombre} size={48} /><span className="diario-fila-txt"><strong>{b.nombre}</strong><span className="muted small">{b.artista}</span></span></a></li>))}</Grupo>}
          {res!.canciones.length > 0 && <Grupo titulo="Canciones">{res!.canciones.map((c, i) => (
            <li key={c.id}><button className="diario-fila" onClick={() => playSongs(res!.canciones, i)}><Cover src={caratulaUrl(c.caratula, 120)} alt={c.titulo} size={48} /><span className="diario-fila-txt"><strong>{c.titulo}</strong><span className="muted small">{c.artista} · {c.album}</span></span></button></li>))}</Grupo>}
          {enDiario.length > 0 && <Grupo titulo={ambito === "peliculas" ? "Películas" : ambito === "series" ? "Series" : ambito === "libros" ? "Libros" : "Series, películas y libros"}>{enDiario.map((i) => (
            <li key={i.id}><button className="diario-fila" onClick={() => abrirDiario(i)}><Cover src={i.poster} alt={i.titulo} size={48} /><span className="diario-fila-txt"><strong>{i.titulo}</strong><span className="muted small">{i.tipo === "tv" ? "Serie" : i.tipo === "book" ? "Libro" : "Película"}{i.anio ? ` · ${i.anio}` : ""}</span></span></button></li>))}</Grupo>}
        </>
      )}
    </div>
  );
}

function Grupo({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  return <section><h2>{titulo}</h2><ul className="diario-lista">{children}</ul></section>;
}

/** «Fuera»: busca en TMDB (series y películas), Google Books / Open Library (libros) y MusicBrainz (discos, solo información). */
function Fuera({ q, ambito }: { q: string; ambito: Ambito }) {
  const [tmdb, setTmdb] = useState<ResultadoTmdb[]>([]);
  const [libros, setLibros] = useState<ResultadoLibro[]>([]);
  const [discos, setDiscos] = useState<ResultadoDisco[]>([]);
  const [cargando, setCargando] = useState(false);
  const [puestos, setPuestos] = useState<Set<string>>(new Set());
  const quiere = (x: string) => ambito === "todo" || ambito === x;
  useEffect(() => {
    if (q.length < 2) { setTmdb([]); setLibros([]); setDiscos([]); return; }
    let vivo = true; setCargando(true);
    const id = setTimeout(async () => {
      const [t1, t2, l, d] = await Promise.all([
        quiere("series") ? api.tmdbBuscar(q, "tv").catch(() => []) : [],
        quiere("peliculas") ? api.tmdbBuscar(q, "movie").catch(() => []) : [],
        quiere("libros") ? api.librosBuscar(q).then((r) => r.resultados, () => []) : [],
        quiere("musica") ? api.discosFuera(q).catch(() => []) : [],
      ]);
      if (vivo) { setTmdb([...t1, ...t2]); setLibros(l); setDiscos(d); setCargando(false); }
    }, 400);
    return () => { vivo = false; clearTimeout(id); };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [q, ambito]);
  const poner = async (clave: string, f: () => Promise<unknown>, msg: string) => {
    try { await f(); setPuestos((p) => new Set(p).add(clave)); notify(msg); } catch (e) { notify((e as Error).message); }
  };
  if (q.length < 2) return <p className="muted">Escribe al menos dos letras para buscar fuera.</p>;
  if (cargando) return <p className="muted">Buscando fuera…</p>;
  if (!tmdb.length && !libros.length && !discos.length) return <p className="muted">No hay nada fuera con «{q}».</p>;
  const boton = (clave: string, txt: string, f: () => Promise<unknown>, msg: string) =>
    puestos.has(clave) ? <span className="muted small">Añadido</span> : <button className="glass-btn glass pill" onClick={() => poner(clave, f, msg)}>{txt}</button>;
  return (
    <>
      {tmdb.length > 0 && <Grupo titulo="Series y películas (TMDB)">{tmdb.map((r) => (
        <li key={`${r.tipo}${r.tmdbId}`}><div className="diario-fila"><Cover src={r.poster} alt={r.titulo} size={48} />
          <span className="diario-fila-txt"><strong>{r.titulo}</strong><span className="muted small">{r.tipo === "tv" ? "Serie" : "Película"}{r.anio ? ` · ${r.anio}` : ""}</span>{r.sinopsis && <span className="muted small clamp2">{r.sinopsis}</span>}</span>
          {boton(`${r.tipo}${r.tmdbId}`, "Seguir", () => api.diarioNuevo({ tipo: r.tipo, tmdb_id: r.tmdbId, titulo: r.titulo, anio: r.anio, poster: r.poster, sinopsis: r.sinopsis, estreno: r.estreno }), "Añadido como pendiente")}</div></li>))}</Grupo>}
      {libros.length > 0 && <Grupo titulo="Libros">{libros.map((r) => (
        <li key={r.extId}><div className="diario-fila"><Cover src={r.poster} alt={r.titulo} size={48} />
          <span className="diario-fila-txt"><strong>{r.titulo}</strong><span className="muted small">{r.autor}{r.anio ? ` · ${r.anio}` : ""}</span>{r.sinopsis && <span className="muted small clamp2">{r.sinopsis}</span>}</span>
          {boton(r.extId, "Quiero leer", () => api.diarioNuevo({ tipo: "book", titulo: r.titulo, autor: r.autor, anio: r.anio, poster: r.poster, sinopsis: r.sinopsis, ext_id: r.extId }), "Añadido a Quiero leer")}</div></li>))}</Grupo>}
      {discos.length > 0 && <Grupo titulo="Discos (solo información)">{discos.map((d) => (
        <li key={d.id}><a className="diario-fila" href={`https://musicbrainz.org/release-group/${d.id}`} target="_blank" rel="noopener noreferrer"><Cover src={d.caratula || null} alt={d.titulo} size={48} />
          <span className="diario-fila-txt"><strong>{d.titulo}</strong><span className="muted small">{d.artista}{d.anio ? ` · ${d.anio}` : ""}{d.tipo ? ` · ${d.tipo}` : ""}</span></span></a></li>))}</Grupo>}
    </>
  );
}
