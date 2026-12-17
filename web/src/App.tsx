import { useCallback, useEffect, useState, useSyncExternalStore } from "react";
import { api, setUnauthorizedHandler } from "./api";
import { Toast } from "./ui";
import { PlayerBar } from "./PlayerBar";
import { Home } from "./screens/Home";
import { PodcastPage } from "./screens/PodcastPage";
import { ListsPage } from "./screens/Lists";
import { Settings } from "./screens/Settings";
import { stop } from "./player";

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
    setUnauthorizedHandler(() => { stop(); setUser(null); });
    api.sesion().then((s) => setUser(s.usuario), () => setUser(null));
  }, []);
  const clearToast = useCallback(() => setToast(null), []);

  if (user === undefined) return <div className="center muted">Cargando…</div>;
  if (user === null) return <Login onLogin={setUser} />;

  const [, section, arg] = route.split("/");
  let page;
  if (section === "podcast" && Number(arg) > 0) page = <PodcastPage key={arg} id={Number(arg)} />;
  else if (section === "listas") page = <ListsPage />;
  else if (section === "ajustes") page = <Settings user={user} onLogout={() => { stop(); setUser(null); }} />;
  else page = <Home />;

  const tab = (href: string, label: string, active: boolean) => (
    <a href={href} className={active ? "active" : ""} aria-current={active ? "page" : undefined}>{label}</a>
  );
  return (
    <div className="app">
      <header className="topbar">
        <a href="#/" className="brand"><img src="/icono.svg" alt="" width={30} height={30} />Mementos</a>
        <nav>
          {tab("#/", "Podcasts", !section || section === "podcast")}
          {tab("#/listas", "Listas", section === "listas")}
          {tab("#/ajustes", "Ajustes", section === "ajustes")}
        </nav>
      </header>
      <main className="content">{page}</main>
      <PlayerBar />
      {toast && <Toast text={toast} onDone={clearToast} />}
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
      <form onSubmit={submit} className="card">
        <img src="/icono.svg" alt="" width={72} height={72} />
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
