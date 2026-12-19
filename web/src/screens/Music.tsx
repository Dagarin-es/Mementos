import { useEffect, useState, type ReactNode } from "react";
import { api, type AlbumM, type ArtistaM, type Cancion, type ListaM } from "../api";
import { Back, Grid, Refresh, Rows, Search, Close } from "../icons";
import { Cover, GlassCover, Modal, confirmar } from "../ui";
import { notify } from "../App";
import * as P from "../player";
import { EditarEtiquetas, useEtiquetasDisponibles } from "./Etiquetas";

// ───────── Lectura con estado ─────────
type Carga<T> = { estado: "cargando" } | { estado: "error"; mensaje: string } | { estado: "ok"; datos: T };

function useCarga<T>(fn: () => Promise<T>, deps: unknown[]): [Carga<T>, () => void] {
  const [c, setC] = useState<Carga<T>>({ estado: "cargando" });
  const [n, setN] = useState(0);
  useEffect(() => {
    let vivo = true;
    setC({ estado: "cargando" });
    fn().then((d) => vivo && setC({ estado: "ok", datos: d }), (e) => vivo && setC({ estado: "error", mensaje: (e as Error).message }));
    return () => { vivo = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, n]);
  return [c, () => setN((x) => x + 1)];
}

function Estado<T>({ c, reintentar, children }: { c: Carga<T>; reintentar?: () => void; children: (d: T) => ReactNode }) {
  if (c.estado === "cargando") return <p className="muted center-pad">Cargando…</p>;
  if (c.estado === "error") return (
    <div className="card musica-error">
      <strong>No se pudo leer la música</strong>
      <p className="muted small">{c.mensaje}</p>
      {reintentar && <button className="glass-btn glass pill" onClick={reintentar}>Reintentar</button>}
    </div>
  );
  return <>{children(c.datos)}</>;
}

// ───────── Lectura de la API Subsonic ─────────
const num = (v: unknown) => (typeof v === "number" ? v : Number(v) || 0);
const arr = (v: unknown): any[] => (Array.isArray(v) ? v : []);
const cancion = (o: any): Cancion => ({
  id: String(o.id), titulo: o.title ?? "", artista: o.artist ?? "", album: o.album ?? "", albumId: o.albumId ?? null,
  pista: num(o.track), anio: num(o.year), segundos: num(o.duration), caratula: o.coverArt ?? String(o.id),
});
const album = (o: any): AlbumM => ({
  id: String(o.id), nombre: o.name ?? o.title ?? "", artista: o.artist ?? "", artistaId: o.artistId ?? null, anio: num(o.year),
  caratula: o.coverArt ?? null, canciones: num(o.songCount), segundos: num(o.duration),
});
const artista = (o: any): ArtistaM => ({ id: String(o.id), nombre: o.name ?? "", caratula: o.coverArt ?? null, albumes: num(o.albumCount) });
const lista = (o: any): ListaM => ({ id: String(o.id), nombre: o.name ?? "", canciones: num(o.songCount), segundos: num(o.duration), caratula: o.coverArt ?? null });

const M = {
  albumes: async () => {
    const todos: AlbumM[] = [];
    for (let off = 0; off < 10_000; off += 500) {
      const r = await api.sub("getAlbumList2", { type: "alphabeticalByName", size: 500, offset: off });
      const l = arr(r.albumList2?.album).map(album);
      todos.push(...l);
      if (l.length < 500) break;
    }
    return todos;
  },
  albumesDelAnio: async (y: number) => arr((await api.sub("getAlbumList2", { type: "byYear", fromYear: y, toYear: y, size: 200 })).albumList2?.album).map(album),
  artistas: async () => arr((await api.sub("getArtists")).artists?.index).flatMap((i) => arr(i.artist)).map(artista),
  artista: async (id: string): Promise<[ArtistaM, AlbumM[]]> => { const a = (await api.sub("getArtist", { id })).artist; return [artista(a), arr(a.album).map(album)]; },
  album: async (id: string): Promise<[AlbumM, Cancion[]]> => { const a = (await api.sub("getAlbum", { id })).album; return [album(a), arr(a.song).map(cancion)]; },
  listas: async () => arr((await api.sub("getPlaylists")).playlists?.playlist).map(lista),
  lista: async (id: string): Promise<[ListaM, Cancion[]]> => { const p = (await api.sub("getPlaylist", { id })).playlist; return [lista(p), arr(p.entry).map(cancion)]; },
  buscar: async (q: string) => {
    const r = (await api.sub("search3", { query: q, artistCount: 20, albumCount: 40, songCount: 60 })).searchResult3 ?? {};
    return { artistas: arr(r.artist).map(artista), albumes: arr(r.album).map(album), canciones: arr(r.song).map(cancion) };
  },
};

const portadasListas = new Map<string, string[]>();
const mmss = (s: number) => (s > 0 ? `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}` : "");
const duracionTxt = (s: number) => { const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60); return h ? `${h} h ${m} min` : `${m} min`; };
const nCanciones = (n: number) => (n === 1 ? "1 canción" : `${n} canciones`);

// ───────── Carátula de playlist: montón de polaroids (opción A) ─────────
export function PortadaLista({ l }: { l: ListaM }) {
  const delServidor = localStorage.getItem("musicaCaratulaServidor") === "1";
  const [urls, setUrls] = useState<string[] | null>(delServidor ? [] : portadasListas.get(l.id) ?? null);
  useEffect(() => {
    if (urls) return;
    let vivo = true;
    M.lista(l.id).then(([, cs]) => {
      const u = [...new Set(cs.map((c) => c.caratula).filter((x): x is string => !!x))].slice(0, 4);
      portadasListas.set(l.id, u);
      if (vivo) setUrls(u);
    }, () => vivo && setUrls([]));
    return () => { vivo = false; };
  }, [l.id, urls]);
  if (!urls || urls.length === 0) return <span className="glass-art"><Cover src={P.caratulaUrl(l.caratula)} alt={l.nombre} /></span>;
  return (
    <span className="glass-art polaroids" aria-label={l.nombre}>
      {urls.map((u, i) => (
        <span key={u} className={`pola pola-${urls.length === 1 ? "solo" : i}`}><img src={P.caratulaUrl(u, 300)!} alt="" loading="lazy" /></span>
      ))}
      <span className="glass-cover-shine" aria-hidden="true" />
    </span>
  );
}

export const listasMusica = () => M.listas();

// ───────── Carátula de playlist al servidor ─────────
function cargarImagen(src: string): Promise<HTMLImageElement> {
  return new Promise((ok, mal) => { const i = new Image(); i.onload = () => ok(i); i.onerror = () => mal(new Error("No se pudo cargar una portada")); i.src = src; });
}

/** Dibuja el montón de polaroids (600×600) y lo sube a Navidrome por el servidor de Mementos. Devuelve lo que contestó Navidrome. */
export async function subirPolaroids(l: ListaM): Promise<string> {
  const ids = (portadasListas.get(l.id) ?? [...new Set((await M.lista(l.id))[1].map((c) => c.caratula).filter((x): x is string => !!x))].slice(0, 4)).slice(0, 4);
  if (!ids.length) return "Sin portadas con las que dibujarla";
  const imgs = await Promise.all(ids.map((u) => cargarImagen(P.caratulaUrl(u, 300)!)));
  const t = 600, cv = document.createElement("canvas");
  cv.width = cv.height = t;
  const c = cv.getContext("2d")!;
  c.fillStyle = "#EDE9FB"; c.fillRect(0, 0, t, t);
  const pos = [[-.17, -.15, -9], [.17, -.11, 7], [-.11, .15, 4], [.12, .13, -5]];
  const lado = t * .56, m = lado * .06;
  imgs.forEach((img, i) => {
    const [fx, fy, ang] = imgs.length === 1 ? [0, 0, -4] : pos[i];
    c.save(); c.translate(t / 2 + t * fx, t / 2 + t * fy); c.rotate((ang * Math.PI) / 180);
    c.shadowColor = "rgba(0,0,0,.35)"; c.shadowBlur = 10; c.shadowOffsetY = 4;
    c.fillStyle = "#FFFDF8"; c.fillRect(-lado / 2, -lado / 2, lado, lado);
    c.shadowColor = "transparent";
    c.drawImage(img, -lado / 2 + m, -lado / 2 + m, lado - 2 * m, lado * .74 - m);
    c.restore();
  });
  const png = await new Promise<Blob>((ok, mal) => cv.toBlob((b) => (b ? ok(b) : mal(new Error("No se pudo dibujar"))), "image/png"));
  return (await api.subirCaratulaLista(l.id, png)).texto;
}

// ───────── Menú de cola ─────────
const contenidoListas = new Map<string, Set<string>>();
/** Nombres de las playlists que contienen la canción (se lee cada playlist una vez). */
async function playlistsDe(id: string): Promise<string[]> {
  const todas = cacheListas ?? (cacheListas = await M.listas());
  await Promise.all(todas.filter((l) => !contenidoListas.has(l.id)).map(async (l) => {
    try { contenidoListas.set(l.id, new Set((await M.lista(l.id))[1].map((c) => c.id))); } catch { /* se salta */ }
  }));
  return todas.filter((l) => contenidoListas.get(l.id)?.has(id)).map((l) => l.nombre);
}
const olvidarListas = () => { cacheListas = null; contenidoListas.clear(); portadasListas.clear(); };

function AnadirALista({ canciones, onClose }: { canciones: Cancion[]; onClose: () => void }) {
  const [c] = useCarga(async () => cacheListas ?? (cacheListas = await M.listas()), []);
  const [nueva, setNueva] = useState("");
  const ids = canciones.map((x) => x.id);
  const hecho = (t: string) => { olvidarListas(); notify(t); onClose(); };
  const poner = (l: ListaM) => api.sub("updatePlaylist", { playlistId: l.id, songIdToAdd: ids }).then(() => hecho(`Añadido a «${l.nombre}»`), (e) => notify(e.message));
  const crear = () => nueva.trim() && api.sub("createPlaylist", { name: nueva.trim(), songId: ids }).then(() => hecho(`Playlist «${nueva.trim()}» creada`), (e) => notify(e.message));
  return (
    <Modal title="Añadir a una playlist" onClose={onClose}>
      <div className="anadir-lista">
        <form onSubmit={(e) => { e.preventDefault(); crear(); }} className="anadir-nueva">
          <input value={nueva} onChange={(e) => setNueva(e.target.value)} placeholder="Nueva playlist…" aria-label="Nombre de la nueva playlist" />
          <button className="glass-btn glass pill" disabled={!nueva.trim()}>Crear</button>
        </form>
        <Estado c={c}>{(l) => <ul className="musica-lista">{l.map((x) => <li key={x.id}><button className="musica-fila" onClick={() => poner(x)}><span className="musica-textos"><strong>{x.nombre}</strong><span className="muted small">{nCanciones(x.canciones)}</span></span></button></li>)}</ul>}</Estado>
      </div>
    </Modal>
  );
}

function InfoCancion({ c, onClose }: { c: Cancion; onClose: () => void }) {
  const [e] = useCarga(async () => {
    const [st, listas] = await Promise.all([api.estadisticaCancion(c.id).catch(() => null), playlistsDe(c.id).catch(() => [])]);
    return { st, listas };
  }, [c.id]);
  return (
    <Modal title={c.titulo} onClose={onClose}>
      <p className="muted">{[c.artista, c.album, c.anio || ""].filter(Boolean).join(" · ")}</p>
      <Estado c={e}>{({ st, listas }) => (
        <ul className="info-cancion">
          <li><strong>Reproducida:</strong> {st ? `${st.plays} ${st.plays === 1 ? "vez" : "veces"} en este navegador` : "todavía no"}</li>
          <li><strong>Última vez:</strong> {st && st.last_played ? new Date(st.last_played).toLocaleString("es-ES") : "—"}</li>
          <li><strong>Tiempo escuchado aquí:</strong> {st ? duracionTxt(Math.round(st.listened_ms / 1000)) : "0 min"}</li>
          <li><strong>En playlists:</strong> {listas.length ? listas.join(", ") : "ninguna"}</li>
        </ul>
      )}</Estado>
    </Modal>
  );
}

function MenuCola({ canciones, una }: { canciones: () => Cancion[]; una?: Cancion }) {
  const [abierto, setAbierto] = useState(false);
  const [anadir, setAnadir] = useState(false);
  const [info, setInfo] = useState(false);
  const hacer = (f: (c: Cancion[]) => void) => () => { setAbierto(false); f(canciones()); };
  return (
    <span className="menu-cola">
      <button className="icon" title="Más opciones" aria-label="Más opciones" onClick={() => setAbierto(!abierto)}>⋮</button>
      {abierto && (
        <>
          <span className="menu-cola-fondo" onClick={() => setAbierto(false)} />
          <span className="menu-cola-lista glass" role="menu">
            <button onClick={hacer(P.songsNow)}>Reproducir ahora</button>
            <button onClick={hacer(P.songsNext)}>Reproducir a continuación</button>
            <button onClick={hacer(P.songsLast)}>Añadir al final de la cola</button>
            <button onClick={hacer(P.songsMix)}>Entremezclar en la cola</button>
            <button onClick={() => { setAbierto(false); setAnadir(true); }}>Añadir a una playlist…</button>
            {una && <button onClick={() => { setAbierto(false); setInfo(true); }}>Información…</button>}
          </span>
        </>
      )}
      {anadir && <AnadirALista canciones={canciones()} onClose={() => setAnadir(false)} />}
      {info && una && <InfoCancion c={una} onClose={() => setInfo(false)} />}
    </span>
  );
}

// ───────── Pantalla principal ─────────
type Pestana = "albumes" | "artistas" | "listas";
let cacheAlbumes: AlbumM[] | null = null, cacheArtistas: ArtistaM[] | null = null, cacheListas: ListaM[] | null = null;

export function MusicaPage({ sub, arg }: { sub?: string; arg?: string }) {
  if (sub === "album" && arg) return <AlbumPage key={arg} id={arg} />;
  if (sub === "artista" && arg) return <ArtistaPage key={arg} id={arg} />;
  if (sub === "lista" && arg) return <ListaPage key={arg} id={arg} />;
  return <Biblioteca />;
}

function Biblioteca() {
  const [tab, setTab] = useState<Pestana>("albumes");
  const [q, setQ] = useState("");
  const [enLista, setEnLista] = useState(localStorage.getItem("musicaLista") === "1");
  const cambiarVista = () => { const v = !enLista; localStorage.setItem("musicaLista", v ? "1" : "0"); setEnLista(v); };
  const [recarga, setRecarga] = useState(0);
  const releer = () => { cacheAlbumes = cacheArtistas = cacheListas = null; portadasListas.clear(); setRecarga((n) => n + 1); };
  return (
    <section className="musica">
      <div className="musica-top">
        <h1>Música</h1>
        <span className="musica-top-btns">
          <button className="glass-btn glass" onClick={cambiarVista} title={enLista ? "Ver en mosaico" : "Ver en lista"} aria-label={enLista ? "Ver en mosaico" : "Ver en lista"}>{enLista ? <Grid /> : <Rows />}</button>
          <button className="glass-btn glass" onClick={releer} title="Volver a leer la biblioteca" aria-label="Volver a leer la biblioteca"><Refresh /></button>
        </span>
      </div>
      <label className="musica-buscar glass">
        <Search />
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Buscar canción, álbum, artista, playlist o año" aria-label="Buscar" />
        {q && <button className="icon" onClick={() => setQ("")} aria-label="Borrar"><Close /></button>}
      </label>
      {q.trim() ? <Busqueda q={q.trim()} /> : (
        <>
          <nav className="segmented glass" aria-label="Música">
            {([["albumes", "Álbumes"], ["artistas", "Artistas"], ["listas", "Playlists"]] as const).map(([id, n]) => (
              <button key={id} className={`seg${tab === id ? " is-on" : ""}`} onClick={() => setTab(id)}>{n}</button>
            ))}
          </nav>
          {tab === "albumes" && <ListaAlbumes enLista={enLista} recarga={recarga} />}
          {tab === "artistas" && <ListaArtistas enLista={enLista} recarga={recarga} />}
          {tab === "listas" && <ListaListas enLista={enLista} recarga={recarga} />}
        </>
      )}
    </section>
  );
}

function Mosaico<T>({ datos, enLista, href, clave, caratula, titulo, sub }: {
  datos: T[]; enLista: boolean; href: (d: T) => string; clave: (d: T) => string; caratula: (d: T) => ReactNode; titulo: (d: T) => string; sub: (d: T) => string;
}) {
  if (!datos.length) return <p className="muted center-pad">No hay nada todavía.</p>;
  return enLista ? (
    <ul className="podcast-list musica-lista">
      {datos.map((d) => (
        <li key={clave(d)}>
          <a href={href(d)} className="musica-fila">
            <span className="musica-mini">{caratula(d)}</span>
            <span className="musica-textos"><strong>{titulo(d)}</strong><span className="muted small">{sub(d)}</span></span>
          </a>
        </li>
      ))}
    </ul>
  ) : (
    <div className="grid">
      {datos.map((d) => (
        <a key={clave(d)} href={href(d)} className="tile">
          {caratula(d)}
          <span className="tile-title">{titulo(d)}</span>
          <span className="muted small tile-sub">{sub(d)}</span>
        </a>
      ))}
    </div>
  );
}

const glass = (src: string | null, alt: string) => <span className="glass-art"><Cover src={src} alt={alt} /></span>;

function ListaAlbumes({ enLista, recarga }: { enLista: boolean; recarga: number }) {
  const [c, otra] = useCarga(async () => cacheAlbumes ?? (cacheAlbumes = await M.albumes()), [recarga]);
  return <Estado c={c} reintentar={otra}>{(l) => <Mosaico datos={l} enLista={enLista} href={(a) => `#/musica/album/${a.id}`} clave={(a) => a.id}
    caratula={(a) => glass(P.caratulaUrl(a.caratula), a.nombre)} titulo={(a) => a.nombre} sub={(a) => [a.artista, a.anio || ""].filter(Boolean).join(" · ")} />}</Estado>;
}
function ListaArtistas({ enLista, recarga }: { enLista: boolean; recarga: number }) {
  const [c, otra] = useCarga(async () => cacheArtistas ?? (cacheArtistas = await M.artistas()), [recarga]);
  return <Estado c={c} reintentar={otra}>{(l) => <Mosaico datos={l} enLista={enLista} href={(a) => `#/musica/artista/${a.id}`} clave={(a) => a.id}
    caratula={(a) => glass(P.caratulaUrl(a.caratula), a.nombre)} titulo={(a) => a.nombre} sub={(a) => (a.albumes === 1 ? "1 álbum" : `${a.albumes} álbumes`)} />}</Estado>;
}
function ListaListas({ enLista, recarga }: { enLista: boolean; recarga: number }) {
  const [c, otra] = useCarga(async () => cacheListas ?? (cacheListas = await M.listas()), [recarga]);
  return <Estado c={c} reintentar={otra}>{(l) => <Mosaico datos={l} enLista={enLista} href={(x) => `#/musica/lista/${x.id}`} clave={(x) => x.id}
    caratula={(x) => <PortadaLista l={x} />} titulo={(x) => x.nombre} sub={(x) => nCanciones(x.canciones)} />}</Estado>;
}

// ───────── Búsqueda ─────────
function Busqueda({ q }: { q: string }) {
  const [c, setC] = useState<Carga<{ listas: ListaM[]; artistas: ArtistaM[]; albumes: AlbumM[]; canciones: Cancion[] }>>({ estado: "cargando" });
  useEffect(() => {
    let vivo = true;
    setC({ estado: "cargando" });
    const t = setTimeout(async () => {
      try {
        const r = await M.buscar(q);
        const todas = cacheListas ?? (cacheListas = await M.listas());
        const anio = /^\d{4}$/.test(q) ? await M.albumesDelAnio(Number(q)).catch(() => []) : [];
        const albumes = [...anio, ...r.albumes].filter((a, i, l) => l.findIndex((x) => x.id === a.id) === i);
        if (vivo) setC({ estado: "ok", datos: { listas: todas.filter((l) => l.nombre.toLowerCase().includes(q.toLowerCase())), artistas: r.artistas, albumes, canciones: r.canciones } });
      } catch (e) { if (vivo) setC({ estado: "error", mensaje: (e as Error).message }); }
    }, 350);
    return () => { vivo = false; clearTimeout(t); };
  }, [q]);
  return (
    <Estado c={c}>{(r) => {
      if (!r.listas.length && !r.artistas.length && !r.albumes.length && !r.canciones.length) return <p className="muted center-pad">Sin resultados para «{q}».</p>;
      return (
        <div className="musica-resultados">
          {r.listas.length > 0 && <><h3>Playlists</h3><ul className="musica-lista">{r.listas.map((l) => <li key={l.id}><a href={`#/musica/lista/${l.id}`} className="musica-fila"><span className="musica-mini"><PortadaLista l={l} /></span><span className="musica-textos"><strong>{l.nombre}</strong><span className="muted small">{nCanciones(l.canciones)}</span></span></a></li>)}</ul></>}
          {r.artistas.length > 0 && <><h3>Artistas</h3><ul className="musica-lista">{r.artistas.map((a) => <li key={a.id}><a href={`#/musica/artista/${a.id}`} className="musica-fila"><span className="musica-mini">{glass(P.caratulaUrl(a.caratula), a.nombre)}</span><span className="musica-textos"><strong>{a.nombre}</strong></span></a></li>)}</ul></>}
          {r.albumes.length > 0 && <><h3>Álbumes</h3><ul className="musica-lista">{r.albumes.map((a) => <li key={a.id}><a href={`#/musica/album/${a.id}`} className="musica-fila"><span className="musica-mini">{glass(P.caratulaUrl(a.caratula), a.nombre)}</span><span className="musica-textos"><strong>{a.nombre}</strong><span className="muted small">{[a.artista, a.anio || ""].filter(Boolean).join(" · ")}</span></span></a></li>)}</ul></>}
          {r.canciones.length > 0 && <><h3>Canciones</h3><Canciones canciones={r.canciones} conPista={false} /></>}
        </div>
      );
    }}</Estado>
  );
}

// ───────── Detalle ─────────
function Canciones({ canciones, conPista, edicion, onCambio }: { canciones: Cancion[]; conPista: boolean; edicion?: { mover: (i: number, d: -1 | 1) => void; quitar: (i: number) => void }; onCambio?: () => void }) {
  const s = P.usePlayer();
  const puedeEtiquetar = useEtiquetasDisponibles() && !edicion;
  const [sel, setSel] = useState<Set<number> | null>(null);
  const [etiquetando, setEtiquetando] = useState(false);
  const alternar = (i: number) => setSel((x) => { const n = new Set(x); n.has(i) ? n.delete(i) : n.add(i); return n; });
  const sonando = s.episode && s.episode.id < 0 ? s.episode.audio_url : "";
  return (
    <>
    {puedeEtiquetar && (
      <div className="musica-seleccion">
        {sel === null ? <button className="glass-btn glass pill" onClick={() => setSel(new Set())}>Seleccionar canciones</button> : (
          <>
            <button className="glass-btn glass pill" onClick={() => setSel(new Set(canciones.map((_, i) => i)))}>Todas</button>
            <button className="primary" disabled={sel.size === 0} onClick={() => setEtiquetando(true)}>Editar etiquetas ({sel.size})</button>
            <button className="glass-btn glass pill" onClick={() => setSel(null)}>Cancelar</button>
          </>
        )}
      </div>
    )}
    {etiquetando && sel && <EditarEtiquetas canciones={[...sel].sort((a, b) => a - b).map((i) => canciones[i])} onClose={() => setEtiquetando(false)} onHecho={() => { setSel(null); onCambio?.(); }} />}
    <ol className="musica-canciones">
      {canciones.map((c, i) => {
        const on = sonando.endsWith(`id=${encodeURIComponent(c.id)}`);
        return (
          <li key={`${i}-${c.id}`} className={on ? "current" : ""}>
            {sel && <input type="checkbox" className="musica-check" checked={sel.has(i)} onChange={() => alternar(i)} aria-label={`Seleccionar ${c.titulo}`} />}
            <button className="musica-cancion" onClick={() => (sel ? alternar(i) : P.playSongs(canciones, i))}>
              {conPista ? <span className="musica-pista muted">{c.pista || ""}</span> : <Cover src={P.caratulaUrl(c.caratula, 100)} alt="" size={40} />}
              <span className="musica-textos"><strong>{c.titulo}</strong><span className="muted small">{conPista ? c.artista : [c.artista, c.album].filter(Boolean).join(" · ")}</span></span>
              <span className="muted small">{mmss(c.segundos)}</span>
            </button>
            {edicion ? (
              <span className="musica-edicion">
                <button className="icon" disabled={i === 0} onClick={() => edicion.mover(i, -1)} title="Subir" aria-label="Subir">↑</button>
                <button className="icon" disabled={i === canciones.length - 1} onClick={() => edicion.mover(i, 1)} title="Bajar" aria-label="Bajar">↓</button>
                <button className="icon" onClick={() => edicion.quitar(i)} title="Quitar de la playlist" aria-label="Quitar de la playlist">✕</button>
              </span>
            ) : <MenuCola canciones={() => [c]} una={c} />}
          </li>
        );
      })}
    </ol>
    </>
  );
}

function Cabecera({ portada, titulo, sub, detalle, canciones }: { portada: ReactNode; titulo: string; sub?: ReactNode; detalle: string; canciones: Cancion[] }) {
  return (
    <header className="musica-cab">
      <div className="musica-cab-art">{portada}</div>
      <div className="musica-cab-info">
        <h1>{titulo}</h1>
        {sub && <p className="musica-cab-sub">{sub}</p>}
        <p className="muted small">{detalle}</p>
        <div className="musica-cab-btns">
          <button className="primary pill-strong" disabled={!canciones.length} onClick={() => P.playSongs(canciones, 0)}>Reproducir</button>
          <button className="glass-btn glass pill" disabled={!canciones.length} onClick={() => P.playSongs(canciones, 0, true)}>Aleatorio</button>
          <MenuCola canciones={() => canciones} />
        </div>
      </div>
    </header>
  );
}

const Atras = () => <a href="#/musica" className="glass-btn glass pill musica-atras"><Back /> Música</a>;

function AlbumPage({ id }: { id: string }) {
  const [c, otra] = useCarga(() => M.album(id), [id]);
  return (
    <section className="musica">
      <Atras />
      <Estado c={c} reintentar={otra}>{([a, cs]) => (
        <>
          <Cabecera portada={<GlassCover src={P.caratulaUrl(a.caratula, 600)} alt={a.nombre} size={220} />} titulo={a.nombre}
            sub={a.artistaId ? <a href={`#/musica/artista/${a.artistaId}`}>{a.artista}</a> : a.artista}
            detalle={[a.anio || "", nCanciones(cs.length), cs.length ? duracionTxt(cs.reduce((t, x) => t + x.segundos, 0)) : ""].filter(Boolean).join(" · ")} canciones={cs} />
          <Canciones canciones={cs} conPista />
        </>
      )}</Estado>
    </section>
  );
}

function ListaPage({ id }: { id: string }) {
  const [c, otra] = useCarga(() => M.lista(id), [id]);
  const [editar, setEditar] = useState(false);
  const aplicar = (f: () => Promise<unknown>) => f().then(() => { olvidarListas(); otra(); }, (e) => notify((e as Error).message));
  return (
    <section className="musica">
      <Atras />
      <Estado c={c} reintentar={otra}>{([l, cs]) => (
        <>
          <Cabecera portada={<div className="musica-cab-polas"><PortadaLista l={l} /></div>} titulo={l.nombre}
            detalle={[nCanciones(cs.length), cs.length ? duracionTxt(cs.reduce((t, x) => t + x.segundos, 0)) : ""].filter(Boolean).join(" · ")} canciones={cs} />
          <div className="musica-cab-btns">
            <button className={`glass-btn glass pill${editar ? " is-on" : ""}`} onClick={() => setEditar(!editar)}>{editar ? "Terminar de editar" : "Editar playlist"}</button>
            <button className="glass-btn glass pill" onClick={() => { notify("Subiendo la carátula…"); subirPolaroids(l).then((t) => notify(t.startsWith("HTTP 2") ? "Carátula subida al servidor" : `No se pudo: ${t}`), (e) => notify((e as Error).message)); }}>Carátula al servidor</button>
            {editar && <button className="glass-btn glass pill" onClick={() => {
              const n = prompt("Nuevo nombre de la playlist", l.nombre)?.trim();
              if (n && n !== l.nombre) aplicar(() => api.sub("updatePlaylist", { playlistId: l.id, name: n }));
            }}>Renombrar</button>}
            {editar && <button className="glass-btn glass pill danger" onClick={async () => {
              if (await confirmar({ titulo: `¿Borrar la playlist «${l.nombre}»?`, texto: "Se borra del servidor de música. Las canciones siguen en tu biblioteca.", aceptar: "Borrar", peligro: true })) {
                api.sub("deletePlaylist", { id: l.id }).then(() => { olvidarListas(); location.hash = "#/musica"; }, (e) => notify((e as Error).message));
              }
            }}>Borrar</button>}
          </div>
          <Canciones canciones={cs} conPista={false} edicion={editar ? {
            // Subsonic no tiene «mover»: se guarda la playlist entera con el nuevo orden
            mover: (i, d) => { const n = cs.map((x) => x.id); [n[i], n[i + d]] = [n[i + d], n[i]]; aplicar(() => api.sub("createPlaylist", { playlistId: l.id, songId: n })); },
            quitar: (i) => aplicar(() => api.sub("updatePlaylist", { playlistId: l.id, songIndexToRemove: i })),
          } : undefined} />
        </>
      )}</Estado>
    </section>
  );
}

function ArtistaPage({ id }: { id: string }) {
  const [c, otra] = useCarga(() => M.artista(id), [id]);
  const enLista = localStorage.getItem("musicaLista") === "1";
  return (
    <section className="musica">
      <Atras />
      <Estado c={c} reintentar={otra}>{([a, albumes]) => (
        <>
          <h1>{a.nombre}</h1>
          <p className="muted">{albumes.length === 1 ? "1 álbum" : `${albumes.length} álbumes`}</p>
          <Mosaico datos={[...albumes].sort((x, y) => y.anio - x.anio)} enLista={enLista} href={(x) => `#/musica/album/${x.id}`} clave={(x) => x.id}
            caratula={(x) => glass(P.caratulaUrl(x.caratula), x.nombre)} titulo={(x) => x.nombre} sub={(x) => String(x.anio || "")} />
        </>
      )}</Estado>
    </section>
  );
}
