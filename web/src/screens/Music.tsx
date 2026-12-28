import { useEffect, useRef, useState, type ReactNode, type CSSProperties } from "react";
import { api, type AlbumM, type ArtistaM, type Cancion, type ListaM, duracion, duracionLarga } from "../api";
import { Back, Calendar as IcoCal, Grid, Heart, QueueNext, Refresh, Rows, Search, Close, Subtitles } from "../icons";
import { CabAcciones } from "../cabecera";
import { leerGuardado } from "../orden";
import { Calendario } from "./Calendario";
import { Estrellas, NotaChip, notaTxt, olvidarNotasMusica, ponerNotaCancion, useNotasMusica } from "../notas";
import { SortMenu, Cover, GlassCover, Modal, confirmar } from "../ui";
import { notify } from "../App";
import * as P from "../player";
import { ASA_ICONO, mover, useReordenar } from "../Reordenar";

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
export const cancion = (o: any): Cancion => ({
  id: String(o.id), titulo: o.title ?? "", artista: o.artist ?? "", album: o.album ?? "", albumId: o.albumId ?? null,
  pista: num(o.track), anio: num(o.year), segundos: num(o.duration), caratula: o.coverArt ?? String(o.id),
});
const album = (o: any): AlbumM => ({
  id: String(o.id), nombre: o.name ?? o.title ?? "", artista: o.artist ?? "", artistaId: o.artistId ?? null, anio: num(o.year),
  creado: String(o.created ?? ""), caratula: o.coverArt ?? null, canciones: num(o.songCount), segundos: num(o.duration),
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

const portadasListas = new Map<string, Polaroid[]>();
const mmss = (s: number) => (s > 0 ? `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}` : "");
const duracionTxt = (s: number) => { const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60); return h ? `${h} h ${m} min` : `${m} min`; };
const nCanciones = (n: number) => (n === 1 ? "1 canción" : `${n} canciones`);

// ───────── Carátula de playlist: montón de polaroids (opción A) ─────────
interface Polaroid { caratula: string; titulo: string; artista: string }
/** Hasta 4 portadas distintas, cada una con la primera canción que la lleva. */
function polaroidsDe(canciones: Cancion[]): Polaroid[] {
  const vistas = new Map<string, Polaroid>();
  for (const c of canciones) if (c.caratula && !vistas.has(c.caratula)) vistas.set(c.caratula, { caratula: c.caratula, titulo: c.titulo, artista: c.artista });
  return [...vistas.values()].slice(0, 4);
}
const espera = (ms: number) => new Promise((r) => setTimeout(r, ms));
/** Lo que falle a la primera (el servidor de música aún preparando) se vuelve a pedir dos veces. */
async function insistir<T>(pedir: (intento: number) => Promise<T>): Promise<T> {
  for (let i = 0; ; i++) {
    try { return await pedir(i); } catch (e) { if (i >= 2) throw e; await espera(700 * (i + 1)); }
  }
}
async function leerPolaroids(id: string): Promise<Polaroid[]> {
  const ya = portadasListas.get(id);
  if (ya) return ya;
  const p = polaroidsDe((await insistir(() => M.lista(id)))[1]);
  portadasListas.set(id, p);
  return p;
}
function cargarImagen(src: string): Promise<HTMLImageElement> {
  return new Promise((ok, mal) => { const i = new Image(); i.onload = () => ok(i); i.onerror = () => mal(new Error("No se pudo cargar una portada")); i.src = src; });
}
const portada = (c: string) => insistir((i) => cargarImagen(P.caratulaUrl(c, 300)! + (i ? `&r=${i}` : "")));
/** Las que de verdad se han podido cargar: el montón se dibuja entero, sin huecos. */
async function fotosDe(id: string) {
  const fotos = await Promise.all((await leerPolaroids(id)).map((p) => portada(p.caratula).then((img) => ({ ...p, img }), () => null)));
  return fotos.filter((f): f is Polaroid & { img: HTMLImageElement } => !!f);
}

/** Dónde cae cada una (en partes del cuadro) y su giro, según cuántas haya. Igual que en la app (`Polaroids.kt`). */
const POSICIONES: number[][][] = [
  [[0, 0, -4]],
  [[-.19, -.14, -7], [.19, .14, 6]],
  [[-.22, -.17, -7], [.22, -.13, 6], [0, .19, -3]],
  [[-.238, -.17, -4], [.238, -.155, 3.5], [-.21, .18, 4], [.22, .17, -5]],
];
const LADO = .5, LADO_SOLA = .72, BORDE = .06, MARGEN = .26;
/** Las de abajo primero, para que las de arriba no pierdan el texto. */
const orden = (n: number) => { const t = Array.from({ length: n }, (_, i) => i); return [...t.slice(2), ...t.slice(0, 2).reverse()]; };

export function PortadaLista({ l }: { l: ListaM }) {
  const delServidor = localStorage.getItem("musicaCaratulaServidor") === "1";
  const [fotos, setFotos] = useState<(Polaroid & { img: HTMLImageElement })[] | null>(null);
  useEffect(() => {
    let vivo = true;
    setFotos(null);
    if (!delServidor) fotosDe(l.id).then((f) => { if (vivo) setFotos(f); }, () => {});
    return () => { vivo = false; };
  }, [l.id, delServidor]);
  if (!fotos || fotos.length === 0) return <span className="glass-art"><Cover src={P.caratulaUrl(l.caratula)} alt={l.nombre} /></span>;
  const n = fotos.length, lado = (n === 1 ? LADO_SOLA : LADO) * 100;
  return (
    <span className="glass-art polaroids" aria-label={l.nombre}>
      {orden(n).map((i) => {
        const f = fotos[i], [x, y, giro] = POSICIONES[n - 1][i];
        return (
          <span key={f.caratula} className="pola" style={{ width: `${lado}%`, left: `${50 + x * 100 - lado / 2}%`, top: `${50 + y * 100 - lado / 2}%`, transform: `rotate(${giro}deg)`, "--lado": lado } as CSSProperties}>
            <img src={f.img.src} alt="" />
            <span className="pola-texto"><b>{f.titulo}</b><small>{f.artista}</small></span>
          </span>
        );
      })}
      <span className="glass-cover-shine" aria-hidden="true" />
    </span>
  );
}

export const listasMusica = () => M.listas();

// ───────── Carátula de playlist al servidor ─────────
/** Recorta el texto con puntos suspensivos para que quepa en el margen. */
function recortar(c: CanvasRenderingContext2D, t: string, ancho: number): string {
  if (c.measureText(t).width <= ancho) return t;
  while (t.length > 1 && c.measureText(`${t}…`).width > ancho) t = t.slice(0, -1);
  return `${t.trimEnd()}…`;
}

/** Dibuja el montón de polaroids (600×600) y lo sube a Navidrome por el servidor de Mementos. Devuelve lo que contestó Navidrome. */
export async function subirPolaroids(l: ListaM): Promise<string> {
  const fotos = await fotosDe(l.id);
  if (!fotos.length) return "Sin portadas con las que dibujarla";
  await document.fonts.load("600 32px Caveat").catch(() => {});
  const t = 600, cv = document.createElement("canvas");
  cv.width = cv.height = t;
  const c = cv.getContext("2d")!;
  c.clearRect(0, 0, t, t); // fondo transparente
  const n = fotos.length, lado = t * (n === 1 ? LADO_SOLA : LADO), m = lado * BORDE, ancho = lado - 2 * m;
  for (const i of orden(n)) {
    const { img, titulo, artista } = fotos[i], [fx, fy, ang] = POSICIONES[n - 1][i];
    c.save(); c.translate(t / 2 + t * fx, t / 2 + t * fy); c.rotate((ang * Math.PI) / 180);
    c.shadowColor = "rgba(0,0,0,.35)"; c.shadowBlur = 10; c.shadowOffsetY = 4;
    c.fillStyle = "#FFFDF8"; c.fillRect(-lado / 2, -lado / 2, lado, lado);
    c.shadowColor = "transparent";
    const abajo = lado / 2 - lado * MARGEN, alto = abajo - (-lado / 2 + m);
    const ch = Math.min(img.height, (img.width * alto) / ancho);
    c.drawImage(img, 0, (img.height - ch) / 2, img.width, ch, -lado / 2 + m, -lado / 2 + m, ancho, alto);
    c.textAlign = "center";
    c.fillStyle = "#1D1B16"; c.font = `600 ${lado * .12}px Caveat, cursive`; c.fillText(recortar(c, titulo, ancho), 0, abajo + lado * .12);
    c.fillStyle = "#5B554A"; c.font = `600 ${lado * .095}px Caveat, cursive`; c.fillText(recortar(c, artista, ancho), 0, abajo + lado * .22);
    c.restore();
  }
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
    <Modal title="Añadir a una playlist" className="info-modal anadir-modal" onClose={onClose} actions={<button className="glass-btn glass pill" onClick={onClose}>Cancelar</button>}>
      <div className="anadir-lista">
        <form onSubmit={(e) => { e.preventDefault(); crear(); }} className="anadir-nueva">
          <input value={nueva} onChange={(e) => setNueva(e.target.value)} placeholder="Nueva playlist…" aria-label="Nombre de la nueva playlist" />
          <button className="glass-btn glass pill" disabled={!nueva.trim()}>Crear</button>
        </form>
        <Estado c={c}>{(l) => <ul className="anadir-listas">{l.map((x) => <li key={x.id}><button type="button" className="glass" onClick={() => poner(x)}><span className="musica-textos"><strong>{x.nombre}</strong><span className="muted small">{nCanciones(x.canciones)}</span></span><b aria-hidden="true">+</b></button></li>)}</ul>}</Estado>
      </div>
    </Modal>
  );
}

function InfoCancion({ c, onClose }: { c: Cancion; onClose: () => void }) {
  const notaDe = useNotasMusica();
  const valorar = (n: number) => ponerNotaCancion(c, n).then((r) => !r.navidrome && notify("Nota guardada en Mementos; no se pudo avisar al servidor de música"), (er) => notify((er as Error).message));
  const [e] = useCarga(async () => {
    const [st, listas] = await Promise.all([api.estadisticaCancion(c.id).catch(() => null), playlistsDe(c.id).catch(() => [])]);
    return { st, listas };
  }, [c.id]);
  return (
    <Modal title={c.titulo} onClose={onClose}>
      <p className="muted">{[c.artista, c.album, c.anio || ""].filter(Boolean).join(" · ")}</p>
      <h3>Tu nota{notaDe(c.id) > 0 ? ` (${notaTxt(notaDe(c.id))})` : ""}</h3>
      <Estrellas valor={notaDe(c.id)} onChange={valorar} size={24} texto={false} />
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
type OrdenAlbum = "titulo" | "artista" | "anio" | "nuevos";
type OrdenNombre = "az" | "za";
const ORDEN_ALBUM: Record<OrdenAlbum, string> = { titulo: "Título (A → Z)", artista: "Artista (A → Z)", anio: "Año (más nuevo primero)", nuevos: "Añadidos recientemente" };
const ORDEN_NOMBRE: Record<OrdenNombre, string> = { az: "Nombre (A → Z)", za: "Nombre (Z → A)" };
const abc = (a: string, b: string) => a.localeCompare(b, "es", { sensitivity: "base" });
function ordenarAlbumes(l: AlbumM[], o: OrdenAlbum): AlbumM[] {
  const s = [...l];
  if (o === "artista") return s.sort((a, b) => abc(a.artista, b.artista) || a.anio - b.anio || abc(a.nombre, b.nombre));
  if (o === "anio") return s.sort((a, b) => b.anio - a.anio || abc(a.nombre, b.nombre));
  if (o === "nuevos") return s.sort((a, b) => (b.creado ?? "").localeCompare(a.creado ?? ""));
  return s.sort((a, b) => abc(a.nombre, b.nombre));
}
const porNombre = <T extends { nombre: string }>(l: T[], o: OrdenNombre) => [...l].sort((a, b) => (o === "za" ? -1 : 1) * abc(a.nombre, b.nombre));
type Pestana = "albumes" | "artistas" | "listas" | "favoritas" | "cola" | "buscar";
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
  const [calendario, setCalendario] = useState(false);
  const [oAlbum, setOAlbum] = useState<OrdenAlbum>(() => leerGuardado("ordenAlbumes", ["titulo", "artista", "anio", "nuevos"], "titulo"));
  const [oArtista, setOArtista] = useState<OrdenNombre>(() => leerGuardado("ordenArtistas", ["az", "za"], "az"));
  const [oLista, setOLista] = useState<OrdenNombre>(() => leerGuardado("ordenListasMusica", ["az", "za"], "az"));
  const guardar = <T extends string>(clave: string, poner: (v: T) => void) => (v: T) => { localStorage.setItem(clave, v); poner(v); };
  const releer = () => { cacheAlbumes = cacheArtistas = cacheListas = null; portadasListas.clear(); olvidarNotasMusica(); setRecarga((n) => n + 1); };
  return (
    <section className="musica">
      {calendario && <Calendario tipoInicial="musica" onClose={() => setCalendario(false)} onAbrir={() => {}} />}
      <CabAcciones>
        <span className="musica-top-btns">
          <button className="glass-btn glass" onClick={cambiarVista} title={enLista ? "Ver en mosaico" : "Ver en lista"} aria-label={enLista ? "Ver en mosaico" : "Ver en lista"}>{enLista ? <Grid /> : <Rows />}</button>
          <button className="glass-btn glass" onClick={releer} title="Volver a leer la biblioteca" aria-label="Volver a leer la biblioteca"><Refresh /></button>
          <button className="glass-btn glass" onClick={() => setCalendario(true)} title="Calendario" aria-label="Calendario"><IcoCal /></button>
        </span>
      </CabAcciones>
      <div className="barra-pestanas">
      <nav className="segmented glass" aria-label="Música">
        {([["albumes", "Álbumes"], ["artistas", "Artistas"], ["listas", "Playlists"]] as const).map(([id, n]) => (
          <button key={id} className={`seg${tab === id ? " is-on" : ""}`} onClick={() => setTab(id)}>{n}</button>
        ))}
        <button className={`seg seg-icon${tab === "favoritas" ? " is-on" : ""}`} onClick={() => setTab("favoritas")} title="Favoritas (8 estrellas o más)" aria-label="Favoritas"><Heart on={tab === "favoritas"} /></button>
        <button className={`seg seg-icon${tab === "cola" ? " is-on" : ""}`} onClick={() => setTab("cola")} title="En cola" aria-label="En cola"><QueueNext /></button>
        <button className="seg seg-icon" onClick={() => { location.hash = "#/buscar/musica"; }} title="Buscar" aria-label="Buscar"><Search /></button>
      </nav>
      {tab === "albumes" && <SortMenu<OrdenAlbum> opciones={["titulo", "artista", "anio", "nuevos"]} valor={oAlbum} onPick={guardar<OrdenAlbum>("ordenAlbumes", setOAlbum)} etiquetas={ORDEN_ALBUM} />}
      {tab === "artistas" && <SortMenu<OrdenNombre> opciones={["az", "za"]} valor={oArtista} onPick={guardar<OrdenNombre>("ordenArtistas", setOArtista)} etiquetas={ORDEN_NOMBRE} />}
      {tab === "listas" && <SortMenu<OrdenNombre> opciones={["az", "za"]} valor={oLista} onPick={guardar<OrdenNombre>("ordenListasMusica", setOLista)} etiquetas={ORDEN_NOMBRE} />}
      </div>
      {tab === "albumes" && <ListaAlbumes enLista={enLista} recarga={recarga} orden={oAlbum} />}
      {tab === "artistas" && <ListaArtistas enLista={enLista} recarga={recarga} orden={oArtista} />}
      {tab === "listas" && <ListaListas enLista={enLista} recarga={recarga} orden={oLista} />}
      {tab === "favoritas" && <Favoritas />}
      {tab === "cola" && <ColaVista musica />}
      {tab === "buscar" && (
        <>
          <label className="musica-buscar glass">
            <Search />
            <input autoFocus value={q} onChange={(e) => setQ(e.target.value)} placeholder="Buscar canción, álbum, artista o playlist" aria-label="Buscar" />
            {q && <button className="icon" onClick={() => setQ("")} aria-label="Borrar"><Close /></button>}
          </label>
          {q.trim() ? <Busqueda q={q.trim()} /> : <p className="muted center-pad">Escribe para buscar en tu música.</p>}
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

function ListaAlbumes({ enLista, recarga, orden }: { enLista: boolean; recarga: number; orden: OrdenAlbum }) {
  const [c, otra] = useCarga(async () => cacheAlbumes ?? (cacheAlbumes = await M.albumes()), [recarga]);
  return <Estado c={c} reintentar={otra}>{(l) => <Mosaico datos={ordenarAlbumes(l, orden)} enLista={enLista} href={(a) => `#/musica/album/${a.id}`} clave={(a) => a.id}
    caratula={(a) => glass(P.caratulaUrl(a.caratula), a.nombre)} titulo={(a) => a.nombre} sub={(a) => [a.artista, a.anio || ""].filter(Boolean).join(" · ")} />}</Estado>;
}
function ListaArtistas({ enLista, recarga, orden }: { enLista: boolean; recarga: number; orden: OrdenNombre }) {
  const [c, otra] = useCarga(async () => cacheArtistas ?? (cacheArtistas = await M.artistas()), [recarga]);
  return <Estado c={c} reintentar={otra}>{(l) => <Mosaico datos={porNombre(l, orden)} enLista={enLista} href={(a) => `#/musica/artista/${a.id}`} clave={(a) => a.id}
    caratula={(a) => glass(P.caratulaUrl(a.caratula), a.nombre)} titulo={(a) => a.nombre} sub={(a) => (a.albumes === 1 ? "1 álbum" : `${a.albumes} álbumes`)} />}</Estado>;
}
function ListaListas({ enLista, recarga, orden }: { enLista: boolean; recarga: number; orden: OrdenNombre }) {
  const [c, otra] = useCarga(async () => cacheListas ?? (cacheListas = await M.listas()), [recarga]);
  const [sel, setSel] = useState<Set<string> | null>(null);
  const [subiendo, setSubiendo] = useState(false);
  const subir = async (todas: ListaM[]) => {
    const marcadas = todas.filter((l) => sel?.has(l.id));
    if (!marcadas.length) return;
    setSubiendo(true);
    let bien = 0; let primero = "";
    for (const l of marcadas) {
      try { const t = await subirPolaroids(l); if (t.startsWith("HTTP 2")) bien++; else primero ||= `${l.nombre}: ${t}`; } catch (e) { primero ||= `${l.nombre}: ${(e as Error).message}`; }
    }
    setSubiendo(false); setSel(null);
    notify(`${bien} subidas, ${marcadas.length - bien} con error${primero ? `. Primero: ${primero}` : ""}`);
  };
  return <Estado c={c} reintentar={otra}>{(l) => (
    <>
      <div className="musica-seleccion">
        {sel === null ? <button className="glass-btn glass pill" onClick={() => setSel(new Set())}>Carátulas al servidor…</button> : (
          <>
            <button className="glass-btn glass pill" onClick={() => setSel(new Set(l.map((x) => x.id)))}>Todas</button>
            <button className="glass-btn glass pill is-on" disabled={sel.size === 0 || subiendo} onClick={() => subir(l)}>{subiendo ? "Subiendo…" : `Subir las marcadas (${sel.size})`}</button>
            <button className="glass-btn glass pill" disabled={subiendo} onClick={() => setSel(null)}>Cancelar</button>
          </>
        )}
      </div>
      {sel === null ? <Mosaico datos={porNombre(l, orden)} enLista={enLista} href={(x) => `#/musica/lista/${x.id}`} clave={(x) => x.id}
        caratula={(x) => <PortadaLista l={x} />} titulo={(x) => x.nombre} sub={(x) => nCanciones(x.canciones)} /> : (
        <ul className="podcast-list musica-lista">
          {porNombre(l, orden).map((x) => (
            <li key={x.id}>
              <label className="musica-fila glass-fila">
                <input type="checkbox" className="musica-check" checked={sel.has(x.id)} onChange={() => setSel((o) => { const n = new Set(o); n.has(x.id) ? n.delete(x.id) : n.add(x.id); return n; })} />
                <span className="musica-mini"><PortadaLista l={x} /></span>
                <span className="musica-textos"><strong>{x.nombre}</strong><span className="muted small">{nCanciones(x.canciones)}</span></span>
              </label>
            </li>
          ))}
        </ul>
      )}
    </>
  )}</Estado>;
}

// ───────── Favoritas: canciones con 8 estrellas o más ─────────
export const NOTA_FAVORITA = 8;
function Favoritas() {
  const notaDe = useNotasMusica();
  const [c, otra] = useCarga(async () => (await api.notasMusica(NOTA_FAVORITA)).map((n): Cancion => ({
    id: n.song_id, titulo: n.title, artista: n.artist, album: n.album, albumId: n.album_id, pista: 0, anio: 0, segundos: n.seconds, caratula: n.cover ?? n.song_id,
  })), []);
  return (
    <Estado c={c} reintentar={otra}>{(l) => {
      // Si cambias una nota desde aquí, la lista se queda como estaba hasta que vuelvas; las que ya no llegan a 8 se ocultan
      const vivas = l.filter((x) => notaDe(x.id) === 0 || notaDe(x.id) >= NOTA_FAVORITA);
      return vivas.length === 0 ? (
        <div className="empty card"><p><strong>Aún no hay ninguna.</strong></p><p className="muted">Aquí salen las canciones a las que das {NOTA_FAVORITA} estrellas o más (de 10).</p></div>
      ) : (
        <>
          <div className="musica-cab-btns">
            <button className="primary pill-strong" onClick={() => P.playSongs(vivas, 0)}>Reproducir</button>
            <button className="glass-btn glass pill" onClick={() => P.playSongs(vivas, 0, true)}>Aleatorio</button>
          </div>
          <Canciones canciones={vivas} conPista={false} />
        </>
      );
    }}</Estado>
  );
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
        const albumes = r.albumes.filter((a, i, l) => l.findIndex((x) => x.id === a.id) === i);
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
// ¿Tiene letra? Se mira poco a poco al verla en pantalla (dos a la vez) y se recuerda mientras la web esté abierta.
const conLetra = new Map<string, boolean>();
const colaLetras: (() => void)[] = [];
let letrasEnCurso = 0;
function mirarLetra(c: Cancion): Promise<boolean> {
  return new Promise((ok) => {
    const ir = () => {
      letrasEnCurso++;
      api.letra(c).then((l) => !!l && l.lineas.length > 0, () => false).then((t) => { conLetra.set(c.id, t); ok(t); }).finally(() => { letrasEnCurso--; colaLetras.shift()?.(); });
    };
    if (letrasEnCurso < 2) ir(); else colaLetras.push(ir);
  });
}
function IconoLetra({ c }: { c: Cancion }) {
  const [t, setT] = useState<boolean | undefined>(conLetra.get(c.id));
  const ref = useRef<HTMLSpanElement>(null);
  useEffect(() => {
    if (t !== undefined) return;
    const el = ref.current;
    if (!el) return;
    let vivo = true;
    const io = new IntersectionObserver((es) => {
      if (es.some((e) => e.isIntersecting)) { io.disconnect(); mirarLetra(c).then((r) => vivo && setT(r)); }
    });
    io.observe(el);
    return () => { vivo = false; io.disconnect(); };
  }, [c.id, t]);
  return <span ref={ref} className={`icono-letra${t ? " si" : ""}`} title={t === undefined ? "Mirando si tiene letra…" : t ? "Tiene letra" : "Sin letra"} aria-label={t ? "Tiene letra" : "Sin letra"}><Subtitles /></span>;
}

function Canciones({ canciones, conPista, edicion, reordenar }: {
  canciones: Cancion[]; conPista: boolean;
  edicion?: { mover: (i: number, d: -1 | 1) => void; quitar: (i: number) => void };
  /** Arrastrar con el asa (playlists propias): de la posición `desde` a `hasta`. */
  reordenar?: (desde: number, hasta: number) => void;
}) {
  const s = P.usePlayer();
  const notaDe = useNotasMusica();
  const sonando = s.episode && s.episode.id < 0 ? s.episode.audio_url : "";
  const ro = useReordenar((a, b) => reordenar?.(a, b));
  return (
    <ol className="musica-canciones" ref={reordenar ? ro.ref : undefined}>
      {canciones.map((c, i) => {
        const on = sonando.endsWith(`id=${encodeURIComponent(c.id)}`);
        const f = reordenar ? ro.fila(i) : { className: "", style: undefined };
        return (
          <li key={`${i}-${c.id}`} className={`${on ? "current" : ""} ${f.className}`} style={f.style}>
            {reordenar && <span className="asa" role="button" aria-label="Arrastrar para reordenar" title="Arrastra para reordenar" {...ro.asa(i)}>{ASA_ICONO}</span>}
            {!conPista && (c.albumId
              ? <a className="musica-cover-link" href={`#/musica/album/${c.albumId}`} title={`Ir al disco: ${c.album}`}><Cover src={P.caratulaUrl(c.caratula, 100)} alt="" size={40} /></a>
              : <Cover src={P.caratulaUrl(c.caratula, 100)} alt="" size={40} />)}
            <button className="musica-cancion" onClick={() => P.playSongs(canciones, i)}>
              {conPista && <span className="musica-pista muted">{c.pista || ""}</span>}
              <span className="musica-textos"><strong>{c.titulo}</strong><span className="muted small">{conPista ? c.artista : [c.artista, c.album].filter(Boolean).join(" · ")}</span></span>
              <NotaChip valor={notaDe(c.id)} />
              <IconoLetra c={c} />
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
  );
}

/** La cola de reproducción (pestaña «En cola» de Música y de Podcasts): lo que suena y lo que viene, con asa para reordenar. */
/** Lo que dura y, si está empezado, lo que le queda. */
function Tiempo({ sec, pos, cancion }: { sec: number; pos: number; cancion: boolean }) {
  if (!sec) return null;
  const txt = (s: number) => (cancion ? duracion(Math.round(s)) : duracionLarga(Math.max(60, Math.round(s))));
  return <span className="cola-tiempo small">{txt(sec)}{!cancion && pos > 5 && sec - pos > 5 ? ` · quedan ${txt(sec - pos)}` : ""}</span>;
}

export function ColaVista({ musica }: { musica: boolean }) {
  const s = P.usePlayer();
  const ro = useReordenar((a, b) => P.moveQueueTo(a, b));
  // Cada sección enseña la suya: si suena la otra cosa, aquí no hay cola
  if (!s.episode || P.esCancion(s.episode) !== musica) return <p className="muted center-pad">{musica ? "No hay nada en la cola de música. Pon música y aquí verás lo que viene." : "No hay nada en la cola de podcasts. Empieza un episodio y aquí verás lo que viene."}</p>;
  const resto = s.queue.slice(s.index + 1);
  return (
    <div className="cola-musica">
      <div className="cola-ahora glass">
        <Cover src={P.artwork(s)} alt="" size={72} />
        <span className="musica-textos"><span className="cola-etq">{s.playing ? "Suena ahora" : "En pausa"}</span><strong>{s.episode.title}</strong><span className="muted small">{s.podcastTitle}</span><Tiempo sec={s.duration || s.episode.duration_sec} pos={s.time} cancion={musica} /></span>
        <button className="icon cola-quitar" onClick={P.removeCurrent} title="Quitar de la cola" aria-label="Quitar de la cola"><Close /></button>
      </div>
      {resto.length === 0 ? <p className="muted center-pad">No hay nada a continuación.</p> : (
        <>
          <div className="upnext-head">
            <h3>A continuación · {resto.length}</h3>
            <span className="upnext-btns">
              <button className="glass-btn glass pill" onClick={P.shuffleQueue}>Mezclar</button>
            </span>
          </div>
          <ul className="upnext glass-list" ref={ro.ref}>
            {resto.map((e, i) => (
              <li key={e.id} {...ro.fila(i)}>
                <span className="asa" role="button" aria-label="Arrastrar para reordenar" title="Arrastra para reordenar" {...ro.asa(i)}>{ASA_ICONO}</span>
                <button className="upnext-play" onClick={() => P.playQueueAt(i)} title="Reproducir ahora">
                  <Cover src={e.image_url ?? e.podcast_image} alt={e.title} size={36} />
                  <span><strong>{e.title}</strong><span className="muted small">{e.podcast_title}</span><Tiempo sec={e.duration_sec} pos={P.puntoSeg(e)} cancion={musica} /></span>
                </button>
                <button className="icon" onClick={() => P.removeFromQueue(i)} title="Quitar de la cola" aria-label="Quitar de la cola"><Close /></button>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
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
            <button className="glass-btn glass pill danger" onClick={async () => {
              if (await confirmar({ titulo: `¿Borrar la playlist «${l.nombre}»?`, texto: "Se borra del servidor de música. Las canciones siguen en tu biblioteca.", aceptar: "Borrar", peligro: true })) {
                api.sub("deletePlaylist", { id: l.id }).then(() => { olvidarListas(); location.hash = "#/musica"; }, (e) => notify((e as Error).message));
              }
            }}>Borrar playlist</button>
          </div>
          <Canciones canciones={cs} conPista={false} reordenar={editar ? undefined : (a, b) => aplicar(() => api.sub("createPlaylist", { playlistId: l.id, songId: mover(cs.map((x) => x.id), a, b) }))} edicion={editar ? {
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
