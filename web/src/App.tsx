import { useCallback, useEffect, useState, useSyncExternalStore } from "react";
import { api, setUnauthorizedHandler } from "./api";
import { ConfirmHost, Toast } from "./ui";
import { MiniHost } from "./MiniPip";
import { CambiosHost, abrirCambios } from "./Cambios";
import { PlayerBar } from "./PlayerBar";
import { VistaPreviaHost } from "./VistaPrevia";
import { Home } from "./screens/Home";
import { PodcastPage } from "./screens/PodcastPage";
import { ListsPage } from "./screens/Lists";
import { Settings, type PestanaAjustes } from "./screens/Settings";
import { NewsPage } from "./screens/News";
import { HeartsPage } from "./screens/Hearts";
import { ColaPage } from "./screens/Cola";
import { Mementos } from "./screens/Mementos";
import { Soon } from "./screens/Soon";
import { Diario } from "./screens/Diario";
import { usePestanas } from "./tabs";
import { MusicaPage } from "./screens/Music";
import { restaurarMusica, stop, alAvisar, vigilarCola, sincronizarNovedades } from "./player";
import { useCounters } from "./counters";
import { useTema, iconoUrl } from "./theme";
import { Book, Film, Gear, Heart, Memento, Mic, Music, QueueNext, Search, Tv } from "./icons";
import { huecoOrdenRef, huecoRef } from "./cabecera";
import { BuscarPage } from "./screens/Buscar";

// Avisos breves en la parte de abajo.
let toastListener: (t: string) => void = () => {};
export const notify = (t: string) => toastListener(t);

function useHash() {
  return useSyncExternalStore(
    (l) => (window.addEventListener("hashchange", l), () => window.removeEventListener("hashchange", l)),
    () => location.hash.replace(/^#/, "") || "/",
  );
}

export function App() {
  const [user, setUser] = useState<string | null | undefined>(undefined);
  const [toast, setToast] = useState<string | null>(null);
  const route = useHash();

  useEffect(() => {
    toastListener = setToast;
    alAvisar((t) => notify(t));
    setUnauthorizedHandler(() => { stop(); setUser(null); });
    api.sesion().then((s) => setUser(s.usuario), () => setUser(null));
  }, []);
  const clearToast = useCallback(() => setToast(null), []);

  if (user === undefined) return <div className="center muted">Cargando…</div>;
  if (user === null) return <Login onLogin={setUser} />;

  return <Shell route={route} user={user} onLogout={() => { stop(); setUser(null); }} toast={toast} clearToast={clearToast} />;
}

/** Secciones del menú inferior. Música, Series y Películas llegarán más adelante. */
const SECCIONES = [
  { id: "podcasts", nombre: "Podcasts", icono: <Mic />, href: "#/" },
  { id: "musica", nombre: "Música", icono: <Music />, href: "#/musica" },
  { id: "series", nombre: "Series", icono: <Tv />, href: "#/series" },
  { id: "peliculas", nombre: "Películas", icono: <Film />, href: "#/peliculas" },
  { id: "libros", nombre: "Libros", icono: <Book />, href: "#/libros" },
  { id: "mementos", nombre: "Mementos", icono: <Memento />, href: "#/mementos" },
];

/** Título de la cabecera según la sección. */
const TITULOS: Record<string, { nombre: string; icono: React.ReactNode }> = {
  podcasts: { nombre: "Podcasts", icono: <Mic /> }, musica: { nombre: "Música", icono: <Music /> }, series: { nombre: "Series", icono: <Tv /> },
  mementos: { nombre: "Mementos", icono: <Memento /> }, peliculas: { nombre: "Películas", icono: <Film /> }, libros: { nombre: "Libros", icono: <Book /> }, ajustes: { nombre: "Ajustes", icono: <Gear /> },
  buscar: { nombre: "Buscar", icono: <Search /> },
};

function Shell({ route, user, onLogout, toast, clearToast }: {
  route: string; user: string; onLogout: () => void; toast: string | null; clearToast: () => void;
}) {
  useEffect(() => { restaurarMusica(); return vigilarCola(); }, []);
  // Lo que entra en Novedades va a la cola aunque no se abra esa pantalla
  useEffect(() => {
    const mirar = () => { api.novedades().then(sincronizarNovedades, () => {}); };
    const pronto = setTimeout(mirar, 4_000);
    const cada = setInterval(mirar, 2 * 60_000);
    document.addEventListener("visibilitychange", mirar);
    return () => { clearTimeout(pronto); clearInterval(cada); document.removeEventListener("visibilitychange", mirar); };
  }, []);
  const counters = useCounters();
  const tema = useTema();
  const [, section, arg, arg2] = route.split("/");
  // Para el aviso de la sección Música: ¿hay servidor configurado? (se vuelve a mirar al entrar en ella)
  const [musicaOk, setMusicaOk] = useState<boolean | undefined>(undefined);
  useEffect(() => {
    if (section === "musica") api.musica().then((m) => setMusicaOk(!!m.usuario && !!(m.urlLocal || m.urlExterna)), () => setMusicaOk(undefined));
  }, [section]);
  const seccion = ["musica", "mementos", "series", "peliculas", "libros", "ajustes", "buscar"].includes(section) ? section : "podcasts";
  const visibles = usePestanas();
  const dock = SECCIONES.filter((s) => visibles.includes(s.id as never));
  // Si la sección de inicio (Podcasts) está oculta, se entra por la primera que se vea
  useEffect(() => {
    if (!section && !visibles.includes("podcasts") && visibles.length > 0) location.hash = SECCIONES.find((s) => s.id === visibles[0])!.href;
  }, [section, visibles]);

  const ajustesHref = section === "musica" ? "#/ajustes/musica" : seccion === "podcasts" ? "#/ajustes/podcasts" : seccion === "series" || seccion === "peliculas" ? "#/ajustes/series" : seccion === "libros" ? "#/ajustes/libros" : seccion === "mementos" ? "#/ajustes/mementos" : "#/ajustes";
  let page;
  if (section === "podcast" && Number(arg) > 0) page = <PodcastPage key={arg} id={Number(arg)} />;
  else if (section === "novedades") page = <NewsPage />;
  else if (section === "corazones") page = <HeartsPage />;
  else if (section === "cola") page = <ColaPage />;
  else if (section === "listas") page = <ListsPage />;
  else if (section === "buscar") page = <BuscarPage ambito={arg} />;
  else if (section === "ajustes") page = <Settings user={user} onLogout={onLogout} pestana={(["podcasts", "musica", "series", "libros", "mementos"].includes(arg) ? arg : "general") as PestanaAjustes} />;
  else if (section === "musica" && musicaOk) page = <MusicaPage sub={arg} arg={arg2} />;
  else if (!section && visibles.length === 0) page = (
    <div className="soon card"><h1>Sin pestañas</h1><p className="muted">Has ocultado todas las pestañas. Puedes volver a mostrarlas en Ajustes → General.</p>
      <a className="primary pill-strong" href="#/ajustes">Ir a Ajustes</a></div>
  );
  else if (seccion === "series") page = <Diario tipo="tv" />;
  else if (seccion === "libros") page = <Diario tipo="book" />;
  else if (seccion === "peliculas") page = <Diario tipo="movie" />;
  else if (seccion === "mementos") page = <Mementos user={user} />;
  else if (seccion !== "podcasts") page = <Soon seccion={SECCIONES.find((s) => s.id === seccion)!.nombre} musicaConfigurada={musicaOk} />;
  else page = <Home />;

  const sub = (href: string, label: string, active: boolean, badge?: number) => (
    <a href={href} className={`seg${active ? " is-on" : ""}`} aria-current={active ? "page" : undefined}>
      {label}{badge ? <span className="count">{badge}</span> : null}
    </a>
  );
  return (
    <div className="app">
      <header className="webbar glass">
        <a href={ajustesHref} className="brand" title="Ajustes" aria-label="Ajustes"><img src={iconoUrl(tema.icono)} alt="" width={34} height={34} /></a>
        <h1 className="cab-titulo">{TITULOS[seccion]?.icono}<span>{TITULOS[seccion]?.nombre}</span></h1>
        <div className="cab-acciones" ref={huecoRef} />
      </header>
      <main className="content">
        {seccion === "podcasts" && section !== "podcast" && (
          <div className="barra-pestanas">
          <nav className="segmented glass" aria-label="Podcasts">
            {sub("#/novedades", "Novedades", section === "novedades", counters.novedades)}
            {sub("#/", "Podcasts", !section)}
            {sub("#/listas", "Listas", section === "listas")}
            <a href="#/corazones" className={`seg seg-icon${section === "corazones" ? " is-on" : ""}`} title="Corazones" aria-label="Corazones"
              aria-current={section === "corazones" ? "page" : undefined}><Heart on={section === "corazones"} /></a>
            <a href="#/cola" className={`seg seg-icon${section === "cola" ? " is-on" : ""}`} title="En cola" aria-label="En cola"
              aria-current={section === "cola" ? "page" : undefined}><QueueNext /></a>
            <a href="#/buscar/podcasts" className="seg seg-icon" title="Buscar en podcasts" aria-label="Buscar en podcasts"><Search /></a>
          </nav>
          <div className="hueco-orden" ref={huecoOrdenRef} />
          </div>
        )}
        {page}
      </main>
      <nav className="dock" aria-label="Secciones">
        <div className="dock-pill glass">
          {dock.map((s) => (
            <a key={s.id} href={s.href} className={`dock-item${seccion === s.id ? " is-on" : ""}`} aria-current={seccion === s.id ? "page" : undefined}>
              {s.icono}
              <span className="dock-label">{s.nombre}</span>
              {s.id === "podcasts" && counters.sinEscuchar > 0 && <span className="dock-badge" title="Episodios sin escuchar">{counters.sinEscuchar > 999 ? "999+" : counters.sinEscuchar}</span>}
            </a>
          ))}
        </div>
      </nav>
      <PlayerBar />
      <VistaPreviaHost />
      {toast && <Toast text={toast} onDone={clearToast} />}
      <div className="app-version glass">Mementos v{__APP_VERSION__} · <a href="#" onClick={(e) => { e.preventDefault(); abrirCambios(); }}>Cambios</a></div>
      <ConfirmHost />
      <CambiosHost />
      <MiniHost />
    </div>
  );
}

function Login({ onLogin }: { onLogin: (u: string) => void }) {
  const [usuario, setUsuario] = useState("");
  const [clave, setClave] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [sinUsuarios, setSinUsuarios] = useState(false);
  useEffect(() => { api.version().then((v) => setSinUsuarios(!v.usuarios), () => {}); }, []);
  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await api.login(usuario.trim(), clave);
      onLogin(usuario.trim());
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setBusy(false);
    }
  };
  return (
    <div className="login">
      <form onSubmit={submit} className="card login-card">
        <img src={iconoUrl(localStorage.getItem("mementos-icono") ?? "2")} alt="" width={72} height={72} />
        <h1>Mementos</h1>
        {sinUsuarios && <p className="warn">Aún no hay ningún usuario. Créalo con el script de instalación (actualizar-mementos.sh).</p>}
        <label>Usuario<input autoComplete="username" value={usuario} onChange={(e) => setUsuario(e.target.value)} required autoFocus /></label>
        <label>Contraseña<input type="password" autoComplete="current-password" value={clave} onChange={(e) => setClave(e.target.value)} required /></label>
        {error && <p className="error">{error}</p>}
        <button className="primary" disabled={busy}>{busy ? "Entrando…" : "Entrar"}</button>
      </form>
    </div>
  );
}
