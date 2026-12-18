import { useEffect, useRef, useState } from "react";
import { api, type Estadisticas } from "../api";
import { notify } from "../App";
import { confirmar } from "../ui";
import { ICONOS, iconoUrl, setIcono, setModo, useTema, type Modo } from "../theme";

export function Settings({ user, onLogout }: { user: string; onLogout: () => void }) {
  const [actual, setActual] = useState("");
  const [nueva, setNueva] = useState("");
  const [repite, setRepite] = useState("");
  const [error, setError] = useState<string | null>(null);
  const tema = useTema();
  const [stats, setStats] = useState<Estadisticas | null>(null);
  useEffect(() => { api.estadisticas().then(setStats, () => {}); }, []);

  const change = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (nueva !== repite) return setError("Las dos contraseñas nuevas no coinciden");
    try {
      await api.cambiarClave(actual, nueva);
      notify("Contraseña cambiada. Vuelve a entrar.");
      onLogout();
    } catch (err) {
      setError((err as Error).message);
    }
  };
  const fichero = useRef<HTMLInputElement>(null);
  const [importando, setImportando] = useState(false);
  const exportar = async () => {
    try {
      const copia = await api.copia();
      const a = document.createElement("a");
      a.href = URL.createObjectURL(new Blob([JSON.stringify(copia, null, 1)], { type: "application/json" }));
      a.download = `mementos-copia-${new Date().toISOString().slice(0, 10)}.json`;
      a.click();
      setTimeout(() => URL.revokeObjectURL(a.href), 5000);
    } catch (e) { notify((e as Error).message); }
  };
  const importar = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0];
    e.target.value = "";
    if (!f) return;
    if (!(await confirmar({ titulo: "¿Importar esta copia?", texto: "Se vuelven a seguir los podcasts que falten y cada episodio queda como en la copia: posición, escuchado y corazón.", aceptar: "Importar" }))) return;
    setImportando(true);
    try {
      const r = await api.importarCopia(JSON.parse(await f.text()));
      notify(`Importado: ${r.podcasts} podcasts y ${r.episodios} episodios${r.fallidos.length ? `. No se pudieron seguir: ${r.fallidos.join(", ")}` : ""}`);
    } catch (err) { notify(`No se pudo importar: ${(err as Error).message}`); }
    setImportando(false);
  };
  const logout = async () => {
    await api.logout().catch(() => {});
    onLogout();
  };

  return (
    <div className="settings">
      <h1 className="large-title">Ajustes</h1>
      <section className="card">
        <h2>Apariencia</h2>
        <div className="segmented glass" role="radiogroup" aria-label="Modo">
          {(["sistema", "claro", "oscuro"] as Modo[]).map((m) => (
            <button key={m} role="radio" aria-checked={tema.modo === m} className={`seg${tema.modo === m ? " is-on" : ""}`} onClick={() => setModo(m)}>
              {m === "sistema" ? "Como el sistema" : m === "claro" ? "Claro" : "Oscuro"}
            </button>
          ))}
        </div>
        <h3>Icono</h3>
        <p className="muted small">El color del icono es el de los botones de reproducir y de lo que está elegido.</p>
        <div className="icon-picker" role="radiogroup" aria-label="Icono">
          {ICONOS.map((i) => (
            <button key={i.id} role="radio" aria-checked={tema.icono === i.id} className={`icon-option${tema.icono === i.id ? " is-on" : ""}`}
              onClick={() => setIcono(i.id)}>
              <img src={iconoUrl(i.id)} alt="" />
              <span>{i.nombre}</span>
            </button>
          ))}
        </div>
      </section>
      <section className="card">
        <h2>Estadísticas de escucha</h2>
        {stats ? (
          <>
            <div className="stats">
              <div className="stat"><b>{horas(stats.hoy_ms)}</b><span className="muted small">Hoy</span></div>
              <div className="stat"><b>{horas(stats.semana_ms)}</b><span className="muted small">7 días</span></div>
              <div className="stat"><b>{horas(stats.total_ms)}</b><span className="muted small">Total</span></div>
            </div>
            <p className="muted small">Episodios escuchados enteros: {stats.terminados_semana} en 7 días · {stats.terminados_total} en total.
              Cuenta lo escuchado en la web desde la versión 0.6; lo que marcas como escuchado con el botón no cuenta.</p>
          </>
        ) : <p className="muted">Cargando…</p>}
      </section>
      <section className="card">
        <h2>Copia de seguridad</h2>
        <p className="muted small">Un solo archivo con tus podcasts, listas, lo que llevas escuchado (con su fecha), corazones, estadísticas y «Mi orden».
          Es el mismo formato que la copia de la app de Android, así que sirve para pasar datos de una a otra.</p>
        <div className="row-actions">
          <button className="glass-btn glass pill" onClick={exportar}>Exportar copia</button>
          <button className="glass-btn glass pill" onClick={() => fichero.current?.click()} disabled={importando}>{importando ? "Importando…" : "Importar copia"}</button>
          <input ref={fichero} type="file" accept="application/json,.json" hidden onChange={importar} />
        </div>
      </section>
      <section className="card">
        <h2>Sesión</h2>
        <p>Has entrado como <strong>{user}</strong>.</p>
        <button onClick={logout}>Cerrar sesión</button>
      </section>
      <section className="card">
        <h2>Cambiar contraseña</h2>
        <form onSubmit={change}>
          <label>Contraseña actual<input type="password" autoComplete="current-password" value={actual} onChange={(e) => setActual(e.target.value)} required /></label>
          <label>Contraseña nueva (mínimo 8)<input type="password" autoComplete="new-password" minLength={8} value={nueva} onChange={(e) => setNueva(e.target.value)} required /></label>
          <label>Repite la nueva<input type="password" autoComplete="new-password" minLength={8} value={repite} onChange={(e) => setRepite(e.target.value)} required /></label>
          {error && <p className="error">{error}</p>}
          <button className="primary">Cambiar</button>
        </form>
      </section>
      <section className="card">
        <h2>Teclado</h2>
        <p className="muted">Espacio: reproducir o pausar · ← / →: 10 s atrás, 30 s adelante · Mayús + ← / →: capítulo anterior o siguiente. También funcionan las teclas multimedia del teclado.</p>
      </section>
      <section className="card">
        <h2>Como aplicación</h2>
        <p className="muted">En Chrome o Edge, el icono de instalar de la barra de direcciones abre Mementos en su propia ventana, como una app de Windows.</p>
      </section>
      <p className="muted small">Mementos web {__APP_VERSION__}</p>
    </div>
  );
}

function horas(ms: number): string {
  const min = Math.floor(ms / 60_000);
  return min >= 60 ? `${Math.floor(min / 60)} h ${min % 60} min` : `${min} min`;
}
