// Búsqueda global: en lo tuyo (podcasts y episodios, música, series y películas del diario) a la vez o por ámbitos.
// Cada sección tiene su lupa, que abre esta pantalla ya con su ámbito.
import { useEffect, useMemo, useState } from "react";
import { api, type ItemDiario } from "../api";
import { Cover } from "../ui";
import { playSongs, caratulaUrl } from "../player";
import { Search } from "../icons";
import type { Cancion } from "../api";

const AMBITOS = [["todo", "Todo"], ["podcasts", "Podcasts"], ["musica", "Música"], ["series", "Series"], ["peliculas", "Películas"]] as const;
type Ambito = (typeof AMBITOS)[number][0];
const arr = <T,>(x: T | T[] | undefined): T[] => (x === undefined ? [] : Array.isArray(x) ? x : [x]);

interface Res {
  podcasts: { id: number; title: string; image_url: string | null }[];
  episodios: { id: number; podcast_id: number; title: string; podcast: string; image_url: string | null }[];
  canciones: Cancion[];
  albumes: { id: string; nombre: string; artista: string; caratula: string | null }[];
  diario: ItemDiario[];
}
const vacio: Res = { podcasts: [], episodios: [], canciones: [], albumes: [], diario: [] };

export function BuscarPage({ ambito: a }: { ambito?: string }) {
  const ambito: Ambito = (AMBITOS.map((x) => x[0]) as string[]).includes(a ?? "") ? (a as Ambito) : "todo";
  const [q, setQ] = useState("");
  const [res, setRes] = useState<Res | null>(null);
  const [cargando, setCargando] = useState(false);
  const [diario, setDiario] = useState<ItemDiario[] | null>(null);
  useEffect(() => { if (ambito === "todo" || ambito === "series" || ambito === "peliculas") api.diarioTodo().then(setDiario, () => setDiario([])); }, [ambito]);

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
      ]);
      if (vivo) { setRes(r); setCargando(false); }
    }, 300);
    return () => { vivo = false; clearTimeout(id); };
  }, [q, ambito]);

  const enDiario = useMemo(() => {
    const t = q.trim().toLowerCase();
    if (t.length < 2 || !diario) return [];
    return diario.filter((i) => i.titulo.toLowerCase().includes(t) && (ambito === "todo" || (ambito === "series" ? i.tipo === "tv" : ambito === "peliculas" ? i.tipo === "movie" : false)));
  }, [q, diario, ambito]);
  const abrirDiario = (i: ItemDiario) => { try { sessionStorage.setItem("abrirDiario", String(i.id)); } catch { /* sin almacenamiento */ } location.hash = i.tipo === "tv" ? "#/series" : "#/peliculas"; };
  const hay = res && (res.podcasts.length + res.episodios.length + res.canciones.length + res.albumes.length) + enDiario.length > 0;

  return (
    <div className="buscar">
      <nav className="segmented glass" aria-label="Dónde buscar">
        {AMBITOS.map(([id, n]) => <a key={id} href={`#/buscar${id === "todo" ? "" : `/${id}`}`} className={`seg${ambito === id ? " is-on" : ""}`} aria-current={ambito === id ? "page" : undefined}>{n}</a>)}
      </nav>
      <div className="buscar-form">
        <input autoFocus value={q} onChange={(e) => setQ(e.target.value)} placeholder={ambito === "todo" ? "Buscar en podcasts, música, series y películas" : `Buscar en ${AMBITOS.find((x) => x[0] === ambito)![1].toLowerCase()}`} aria-label="Buscar" />
        <span className="muted"><Search /></span>
      </div>
      {q.trim().length < 2 ? <p className="muted">Escribe al menos dos letras.</p> : cargando && !res ? <p className="muted">Buscando…</p> : !hay ? <p className="muted">No hay nada con «{q.trim()}».</p> : (
        <>
          {res!.podcasts.length > 0 && <Grupo titulo="Podcasts">{res!.podcasts.map((p) => (
            <li key={p.id}><a className="diario-fila" href={`#/podcast/${p.id}`}><Cover src={p.image_url} alt={p.title} size={48} /><span className="diario-fila-txt"><strong>{p.title}</strong></span></a></li>))}</Grupo>}
          {res!.episodios.length > 0 && <Grupo titulo="Episodios">{res!.episodios.map((e) => (
            <li key={e.id}><a className="diario-fila" href={`#/podcast/${e.podcast_id}`}><Cover src={e.image_url} alt={e.title} size={48} /><span className="diario-fila-txt"><strong>{e.title}</strong><span className="muted small">{e.podcast}</span></span></a></li>))}</Grupo>}
          {res!.albumes.length > 0 && <Grupo titulo="Álbumes">{res!.albumes.map((b) => (
            <li key={b.id}><a className="diario-fila" href={`#/musica/album/${b.id}`}><Cover src={caratulaUrl(b.caratula, 120)} alt={b.nombre} size={48} /><span className="diario-fila-txt"><strong>{b.nombre}</strong><span className="muted small">{b.artista}</span></span></a></li>))}</Grupo>}
          {res!.canciones.length > 0 && <Grupo titulo="Canciones">{res!.canciones.map((c, i) => (
            <li key={c.id}><button className="diario-fila" onClick={() => playSongs(res!.canciones, i)}><Cover src={caratulaUrl(c.caratula, 120)} alt={c.titulo} size={48} /><span className="diario-fila-txt"><strong>{c.titulo}</strong><span className="muted small">{c.artista} · {c.album}</span></span></button></li>))}</Grupo>}
          {enDiario.length > 0 && <Grupo titulo={ambito === "peliculas" ? "Películas" : ambito === "series" ? "Series" : "Series y películas"}>{enDiario.map((i) => (
            <li key={i.id}><button className="diario-fila" onClick={() => abrirDiario(i)}><Cover src={i.poster} alt={i.titulo} size={48} /><span className="diario-fila-txt"><strong>{i.titulo}</strong><span className="muted small">{i.tipo === "tv" ? "Serie" : "Película"}{i.anio ? ` · ${i.anio}` : ""}</span></span></button></li>))}</Grupo>}
        </>
      )}
    </div>
  );
}

function Grupo({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  return <section><h2>{titulo}</h2><ul className="diario-lista">{children}</ul></section>;
}
