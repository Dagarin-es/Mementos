import { abrirCambios } from "../Cambios";
import { useEffect, useRef, useState } from "react";
import { api, type AjustesCopia, type CodigoTrakt, type Estadisticas, type EstadoTrakt, type EstadoJellyfin, type BibliotecaJellyfin, type ProgresoTrakt, type FormatoAudio, type MusicaCfg, type ResultadoPing, type EstadoHistorial } from "../api";
import type { ResumenSpotify } from "../api";
import { notify } from "../App";
import { confirmar } from "../ui";
import { ExportarCard } from "./Exportar";
import { TODAS, ponerPestanas, usePestanas, type IdPestana } from "../tabs";
import { ICONOS, iconoUrl, setIcono, setModo, useTema, type Modo } from "../theme";

export type PestanaAjustes = "general" | "podcasts" | "musica" | "series" | "libros" | "mementos";

export function Settings({ user, onLogout, pestana = "general" }: { user: string; onLogout: () => void; pestana?: PestanaAjustes }) {
  const [actual, setActual] = useState("");
  const [nueva, setNueva] = useState("");
  const [repite, setRepite] = useState("");
  const [error, setError] = useState<string | null>(null);
  const tema = useTema();
  const [general, setGeneral] = useState<"apariencia" | "sincro" | "varios">("apariencia");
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
  const logout = async () => {
    await api.logout().catch(() => {});
    onLogout();
  };

  return (
    <div className="settings">
      <nav className="segmented glass ajustes-tabs" aria-label="Secciones de ajustes">
        {([["general", "General", "#/ajustes"], ["podcasts", "Podcasts", "#/ajustes/podcasts"], ["musica", "Música", "#/ajustes/musica"], ["series", "Series y pelis", "#/ajustes/series"], ["libros", "Libros", "#/ajustes/libros"], ["mementos", "Mementos", "#/ajustes/mementos"]] as const).map(([id, nombre, href]) => (
          <a key={id} href={href} className={`seg${pestana === id ? " is-on" : ""}`} aria-current={pestana === id ? "page" : undefined}>{nombre}</a>
        ))}
      </nav>
      {pestana === "general" && (
        <div className="segmented glass ajustes-sub" role="tablist" aria-label="Ajustes generales">
          {([["apariencia", "Apariencia"], ["sincro", "Sincronización"], ["varios", "Varios"]] as const).map(([id, nombre]) => (
            <button key={id} role="tab" aria-selected={general === id} className={`seg${general === id ? " is-on" : ""}`} onClick={() => setGeneral(id)}>{nombre}</button>
          ))}
        </div>
      )}
      {pestana === "general" && general === "apariencia" && (<>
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
      <PestanasCard />
      </>)}
      {pestana === "general" && general === "varios" && (<>
      <CopiaAutoCard />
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
      </>)}
      {pestana === "musica" && <><MusicaCard /><NavidromeCard /><SpotifyCard /></>}
      {pestana === "series" && (<><TmdbCard /><TraktCard /><JellyfinCard /></>)}
      {pestana === "libros" && <LibrosCard />}
      {pestana === "mementos" && <section className="card"><h2>Mementos</h2><p className="muted small">Qué quieres recordar y de cuándo se elige en la propia pantalla Mementos. Los colores salen del icono elegido en General.</p></section>}
      {pestana === "podcasts" && (
        <section className="card">
          <h2>Podcasts</h2>
          <OpmlCard />
          <p className="muted">En la web no hay más ajustes de podcasts por ahora: el servidor busca episodios nuevos cada hora. Las descargas automáticas de Novedades y el espacio de lo descargado están en la app de Android.</p>
        </section>
      )}
      {pestana === "general" && general === "sincro" && (<>
      <section className="card">
        <h2>App de Android</h2>
        <p className="muted small">Lo que hagas en el móvil y aquí se sincroniza solo. En la app, en Ajustes → General → Sincronización, pon la dirección de esta web y tu usuario:</p>
        <p><strong>{location.origin}</strong> · <strong>{user}</strong></p>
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
        <ExportarCard />
      </>)}
      {pestana === "general" && general === "varios" && (<>
      <section className="card">
        <h2>Teclado</h2>
        <p className="muted">Espacio: reproducir o pausar · ← / →: 10 s atrás, 30 s adelante · Mayús + ← / →: capítulo anterior o siguiente. También funcionan las teclas multimedia del teclado.</p>
      </section>
      <section className="card">
        <h2>Como aplicación</h2>
        <p className="muted">En Chrome o Edge, el icono de instalar de la barra de direcciones abre Mementos en su propia ventana, como una app de Windows.</p>
      </section>
      <p className="muted small">Mementos web {__APP_VERSION__} · <a href="#" onClick={(e) => { e.preventDefault(); abrirCambios(); }}>Ver los cambios (changelog)</a></p>
      </>)}
    </div>
  );
}

function horas(ms: number): string {
  const min = Math.floor(ms / 60_000);
  return min >= 60 ? `${Math.floor(min / 60)} h ${min % 60} min` : `${min} min`;
}

const FORMATOS: { id: FormatoAudio; nombre: string }[] = [{ id: "original", nombre: "Original" }, { id: "mp3", nombre: "MP3" }, { id: "opus", nombre: "Opus" }, { id: "aac", nombre: "AAC" }];
const KBPS = [0, 96, 128, 192, 256, 320];
const TIEMPOS = [10, 15, 30, 60];
const VACIA: MusicaCfg = {
  urlLocal: "", urlExterna: "", usuario: "", certPropio: false, timeoutSeg: 15, scrobble: true,
  formatoWifi: "original", kbpsWifi: 0, formatoDatos: "mp3", kbpsDatos: 128,
};

function resumen(r: ResultadoPing): string {
  if (!r.ok) return `${r.etiqueta}: ${r.error ?? "no responde"}`;
  return [`${r.etiqueta}: conectado`, r.servidor && (r.versionServidor ? `${r.servidor} ${r.versionServidor}` : r.servidor), r.versionApi && `API ${r.versionApi}`, r.openSubsonic && "OpenSubsonic", `${r.ms} ms`]
    .filter(Boolean).join(" · ");
}

/** Ajustes → Música: traer el historial antiguo de Spotify (el .zip que Spotify entrega), con el tutorial. */
function NavidromeCard() {
  const [e, setE] = useState<EstadoHistorial | null>(null);
  const [fallo, setFallo] = useState("");
  useEffect(() => { api.historialNavidrome().then(setE, () => {}); }, []);
  useEffect(() => {
    if (!e?.enMarcha) return;
    const t = setTimeout(() => api.historialNavidrome().then(setE, () => setE({ ...e })), 1500);
    return () => clearTimeout(t);
  }, [e]);
  return (
    <section className="card">
      <h2>Historial de Navidrome</h2>
      <p className="muted small">Trae al calendario y a tus Mementos lo que tu Navidrome tenga apuntado (versión 0.64 o posterior). Cada escucha cuenta la canción entera, así que los minutos son aproximados. Repetirlo no duplica nada.</p>
      <div className="row-actions">
        <button type="button" className="primary" disabled={e?.enMarcha} onClick={() => { setFallo(""); api.historialNavidrome(true).then(setE, (x: Error) => setFallo(x.message)); }}>Importar el historial</button>
      </div>
      {e?.enMarcha && <p className="small">{e.paso || "Importando…"}</p>}
      {e && !e.enMarcha && e.nuevas !== undefined && (
        <p className="ok-text small">{e.nuevas ? `Importadas ${e.nuevas.toLocaleString("es-ES")} escuchas.` : "Ya estaba todo importado."}{e.sinCancion ? ` ${e.sinCancion.toLocaleString("es-ES")} son de canciones que ya no están en tu biblioteca.` : ""}</p>
      )}
      {(fallo || e?.error) && !e?.enMarcha && <p className="error small">{fallo || e?.error}</p>}
    </section>
  );
}

function SpotifyCard() {
  const [zip, setZip] = useState<File | null>(null);
  const [previo, setPrevio] = useState<ResumenSpotify | null>(null);
  const [ocupado, setOcupado] = useState("");
  const [hecho, setHecho] = useState("");
  const [fallo, setFallo] = useState("");
  const anio = (ms: number) => new Date(ms).getFullYear();
  const enviar = async (f: File, confirmar: boolean) => {
    setOcupado(confirmar ? "Importando…" : "Leyendo el .zip…"); setFallo(""); setHecho("");
    try {
      const r = await api.importarSpotify(f, confirmar);
      if (confirmar) { setHecho(r.nuevas ? `Importadas ${r.nuevas.toLocaleString("es-ES")} escuchas.` : "Ya estaba todo importado."); setPrevio(null); setZip(null); }
      else { setPrevio(r); setZip(f); }
    } catch (e) { setFallo((e as Error).message); setPrevio(null); }
    setOcupado("");
  };
  return (
    <section className="card">
      <h2>Historial de Spotify</h2>
      <p className="muted small">Trae lo que escuchaste en Spotify al calendario y a tus Mementos. Se hace una sola vez, con el fichero que Spotify te envía.</p>
      <details>
        <summary>Cómo pedirlo, paso a paso</summary>
        <ol className="pasos">
          <li>Abre la <a href="https://www.spotify.com/es/account/privacy/" target="_blank" rel="noreferrer">página de privacidad de tu cuenta de Spotify</a> en el navegador (no vale la app).</li>
          <li>Baja hasta «Descargar tus datos», marca solo <strong>Historial de reproducción ampliado</strong> y solicítalo. El paquete normal solo trae el último año.</li>
          <li>Si te llega un correo para confirmar la petición, acéptalo.</li>
          <li>Espera: Spotify puede tardar hasta 30 días. Te avisará por correo.</li>
          <li>Descarga el .zip y elígelo aquí, sin descomprimir.</li>
        </ol>
      </details>
      <label className="glass-btn glass pill boton-fichero">{ocupado || "Elegir el .zip de Spotify"}
        <input type="file" accept=".zip,application/zip" hidden disabled={!!ocupado} onChange={(e) => { const f = e.target.files?.[0]; e.target.value = ""; if (f) void enviar(f, false); }} />
      </label>
      {previo && zip && (
        <>
          <p><strong>{previo.canciones.toLocaleString("es-ES")}</strong> escuchas de canciones (30 s o más), de {anio(previo.desde)} a {anio(previo.hasta)}.</p>
          <div className="row-actions">
            <button type="button" className="glass-btn glass pill" onClick={() => { setPrevio(null); setZip(null); }}>Cancelar</button>
            <button type="button" className="primary" disabled={!!ocupado} onClick={() => enviar(zip, true)}>Importar</button>
          </div>
        </>
      )}
      {hecho && <p className="ok-text small">{hecho}</p>}
      {fallo && <p className="error small">{fallo}</p>}
      <p className="muted small">Solo canciones (sin podcasts). Del fichero no se guarda la dirección IP ni ningún otro dato. Repetirlo no duplica nada.</p>
    </section>
  );
}

/** Ajustes → Música: el servidor Subsonic / OpenSubsonic (Navidrome, Gonic…). */
function MusicaCard() {
  const [cfg, setCfg] = useState<MusicaCfg>(VACIA);
  const [pass, setPass] = useState("");
  const [tienePass, setTienePass] = useState(false);
  const [res, setRes] = useState<ResultadoPing[] | null>(null);
  const [probando, setProbando] = useState(false);
  const [delServidor, setDelServidor] = useState(localStorage.getItem("musicaCaratulaServidor") === "1");
  useEffect(() => { api.musica().then(({ tienePassword, ...c }) => { setCfg(c); setTienePass(tienePassword); }, () => {}); }, []);
  const cambia = <K extends keyof MusicaCfg>(k: K, v: MusicaCfg[K]) => { setCfg((c) => ({ ...c, [k]: v })); setRes(null); };
  const guardar = async () => {
    try {
      const { tienePassword, ...c } = await api.guardarMusica({ ...cfg, ...(pass ? { password: pass } : {}) });
      setCfg(c); setTienePass(tienePassword); setPass("");
      notify("Guardado.");
    } catch (e) { notify((e as Error).message); }
  };
  const probar = async () => {
    setProbando(true); setRes(null);
    try { setRes(await api.probarMusica({ ...cfg, ...(pass ? { password: pass } : {}) })); } catch (e) { notify((e as Error).message); }
    setProbando(false);
  };
  const calidad = (titulo: string, f: FormatoAudio, k: number, onF: (f: FormatoAudio) => void, onK: (k: number) => void) => (
    <>
      <h3>{titulo}</h3>
      <div className="segmented glass" role="radiogroup" aria-label={titulo}>
        {FORMATOS.map((o) => <button type="button" key={o.id} role="radio" aria-checked={f === o.id} className={`seg${f === o.id ? " is-on" : ""}`} onClick={() => onF(o.id)}>{o.nombre}</button>)}
      </div>
      {f !== "original" && (
        <div className="segmented glass" role="radiogroup" aria-label={`${titulo}: tasa máxima`}>
          {KBPS.map((v) => <button type="button" key={v} role="radio" aria-checked={k === v} className={`seg${k === v ? " is-on" : ""}`} onClick={() => onK(v)}>{v === 0 ? "Sin límite" : `${v}`}</button>)}
        </div>
      )}
    </>
  );
  return (
    <section className="card musica-form">
      <h2>Música</h2>
      <p className="muted small">Tu servidor de música (Subsonic u OpenSubsonic: Navidrome, Gonic…).
        La contraseña se guarda cifrada en el servidor de Mementos. La prueba la hace el servidor, así que las direcciones tienen que ser alcanzables desde él.</p>
      <label>Dirección en casa (wifi)<input value={cfg.urlLocal} placeholder="http://192.168.1.20:4533" onChange={(e) => cambia("urlLocal", e.target.value)} autoComplete="off" /></label>
      <label>Dirección fuera de casa<input value={cfg.urlExterna} placeholder="https://musica.tudominio.es" onChange={(e) => cambia("urlExterna", e.target.value)} autoComplete="off" /></label>
      <p className="muted small">Con wifi la app de Android prueba primero la de casa y, si no responde, usa la de fuera. Basta con una.</p>
      <label>Usuario<input value={cfg.usuario} onChange={(e) => cambia("usuario", e.target.value)} autoComplete="off" /></label>
      <label>Contraseña<input type="password" value={pass} placeholder={tienePass ? "Guardada (escribe otra para cambiarla)" : ""} onChange={(e) => { setPass(e.target.value); setRes(null); }} autoComplete="new-password" /></label>
      {calidad("Calidad con wifi", cfg.formatoWifi, cfg.kbpsWifi, (f) => cambia("formatoWifi", f), (k) => cambia("kbpsWifi", k))}
      {calidad("Calidad con datos móviles", cfg.formatoDatos, cfg.kbpsDatos, (f) => cambia("formatoDatos", f), (k) => cambia("kbpsDatos", k))}
      <h3>Avanzado</h3>
      <label className="check"><input type="checkbox" checked={cfg.certPropio} onChange={(e) => cambia("certPropio", e.target.checked)} /> Certificado propio (autofirmado): acepta el de tus direcciones</label>
      <label className="check"><input type="checkbox" checked={cfg.scrobble} onChange={(e) => cambia("scrobble", e.target.checked)} /> Registrar lo que escuchas en el servidor (scrobble)</label>
      <label className="check"><input type="checkbox" checked={delServidor} onChange={(e) => { localStorage.setItem("musicaCaratulaServidor", e.target.checked ? "1" : "0"); setDelServidor(e.target.checked); }} /> Carátulas de playlist del servidor (apagado: montón de polaroids de Mementos; solo en este navegador)</label>
      <div className="segmented glass" role="radiogroup" aria-label="Tiempo de espera">
        {TIEMPOS.map((v) => <button type="button" key={v} role="radio" aria-checked={cfg.timeoutSeg === v} className={`seg${cfg.timeoutSeg === v ? " is-on" : ""}`} onClick={() => cambia("timeoutSeg", v)}>{v} s</button>)}
      </div>
      <div className="row-actions">
        <button type="button" className="glass-btn glass pill" onClick={guardar}>Guardar</button>
        <button type="button" className="primary" onClick={probar} disabled={probando}>{probando ? "Probando…" : "Probar conexión"}</button>
      </div>
      {res?.map((r) => <p key={r.etiqueta} className={r.ok ? "ok-text small" : "error small"}>{resumen(r)}</p>)}
    </section>
  );
}

const NOMBRES_PESTANA: Record<IdPestana, string> = { podcasts: "Podcasts", musica: "Música", mementos: "Mementos", series: "Series", peliculas: "Películas", libros: "Libros" };

/** Ajustes → General: qué pestañas se ven en el menú inferior (solo en este navegador). */
function PestanasCard() {
  const visibles = usePestanas();
  const cambia = (id: IdPestana, on: boolean) => ponerPestanas(on ? [...visibles, id] : visibles.filter((x) => x !== id));
  return (
    <section className="card">
      <h2>Pestañas</h2>
      <p className="muted small">Elige las que quieres ver en el menú inferior. Ajustes siempre está disponible pulsando el logo de Mementos.</p>
      <div className="pestanas-lista">
      {TODAS.map((id) => (
        <label key={id} className="check"><input type="checkbox" checked={visibles.includes(id)} onChange={(e) => cambia(id, e.target.checked)} /> {NOMBRES_PESTANA[id]}</label>
      ))}
      </div>
    </section>
  );
}

/** Ajustes → General: la clave de TMDB para buscar series y películas. Se guarda cifrada en el servidor y no sale de él. */
function TmdbCard() {
  const [tiene, setTiene] = useState<boolean | null>(null);
  const [clave, setClave] = useState("");
  const [aviso, setAviso] = useState<string | null>(null);
  useEffect(() => { api.tmdb().then((t) => setTiene(t.tieneClave), () => setTiene(null)); }, []);
  const guardar = async (c: string) => {
    try { const r = await api.tmdbClave(c); setTiene(r.tieneClave); setClave(""); setAviso(c ? "Clave guardada." : "Clave borrada."); } catch (e) { setAviso((e as Error).message); }
  };
  return (
    <section className="card">
      <h2>Series y películas (TMDB)</h2>
      <p className="muted small">Mementos busca series y películas en TMDB (The Movie Database), que da títulos, sinopsis y carátulas en español. Hace falta una clave gratuita:</p>
      <ol className="muted small pasos">
        <li>Crea una cuenta gratuita en <a href="https://www.themoviedb.org/signup" target="_blank" rel="noreferrer">themoviedb.org</a> y confírmala por correo.</li>
        <li>Entra en <a href="https://www.themoviedb.org/settings/api" target="_blank" rel="noreferrer">Ajustes → API</a> y pide una clave («Developer», uso personal; basta decir que es para un diario privado).</li>
        <li>Copia la «Clave de la API» (32 caracteres) o el «Token de acceso de lectura» y pégala aquí.</li>
      </ol>
      <p className="small">{tiene === null ? "" : tiene ? "✓ Hay una clave guardada." : "Aún no hay clave."}</p>
      <label>Clave de TMDB<input type="password" value={clave} onChange={(e) => setClave(e.target.value)} placeholder={tiene ? "•••••••• (deja vacío para no cambiarla)" : "Pega aquí la clave"} autoComplete="off" /></label>
      <div className="row">
        <button className="primary pill-strong" disabled={!clave.trim()} onClick={() => guardar(clave)}>Guardar clave</button>
        {tiene && <button className="glass-btn glass pill" onClick={() => guardar("")}>Borrar clave</button>}
      </div>
      {aviso && <p className="muted small">{aviso}</p>}
      <p className="muted small">Cada sitio guarda la suya: esta es la del servidor; la app de Android tiene la suya en su propio Ajustes. La clave no va en las copias de seguridad.</p>
      <div style={{ display: "flex", alignItems: "center", gap: 16, marginTop: 10 }}>
        <p className="muted small" style={{ flex: 1, margin: 0, lineHeight: 1.5 }}>Los datos y las carátulas de series y películas vienen de <a href="https://www.themoviedb.org/" target="_blank" rel="noreferrer">TMDB</a>. This product uses the TMDB API but is not endorsed or certified by TMDB.</p>
        <a href="https://www.themoviedb.org/" target="_blank" rel="noreferrer" style={{ flex: "none", display: "flex" }}><img src="/tmdb.svg" alt="TMDB" style={{ height: "3em", width: "auto", maxWidth: 110 }} /></a>
      </div>
    </section>
  );
}

/** Ajustes → Series y películas: Jellyfin (solo lectura). Direcciones, clave de API, usuario y bibliotecas a sincronizar. Todo desde el servidor. */
function JellyfinCard() {
  const [st, setSt] = useState<EstadoJellyfin | null>(null);
  const [casa, setCasa] = useState("");
  const [fuera, setFuera] = useState("");
  const [clave, setClave] = useState("");
  const [usuarios, setUsuarios] = useState<{ id: string; nombre: string }[]>([]);
  const [bibs, setBibs] = useState<BibliotecaJellyfin[]>([]);
  const [prog, setProg] = useState<ProgresoTrakt | null>(null);
  const [aviso, setAviso] = useState<string | null>(null);
  const [ocupado, setOcupado] = useState(false);
  const cargarBibs = () => api.jellyfinBibliotecas().then(setBibs, (e) => setAviso((e as Error).message));
  useEffect(() => {
    api.jellyfin().then((e) => { setSt(e); setCasa(e.urlCasa); setFuera(e.urlFuera); if (e.usuarioId && e.tieneClave) cargarBibs(); }, () => setSt(null));
    api.jellyfinProgreso().then((p) => p.estado === "corriendo" && setProg(p), () => {});
  }, []);
  useEffect(() => {
    if (prog?.estado !== "corriendo") { if (prog?.estado === "listo") api.jellyfin().then(setSt, () => {}); return; }
    const t = setInterval(() => api.jellyfinProgreso().then(setProg, () => {}), 1500);
    return () => clearInterval(t);
  }, [prog?.estado]);
  const conectar = async () => {
    setOcupado(true); setAviso(null);
    try {
      setSt(await api.jellyfinGuardar({ urlCasa: casa, urlFuera: fuera, clave })); setClave("");
      const us = await api.jellyfinUsuarios(); setUsuarios(us);
      if (us.length === 1) { setSt(await api.jellyfinGuardar({ usuarioId: us[0].id, usuarioNombre: us[0].nombre })); await cargarBibs(); }
      else setAviso(us.length ? "Elige el usuario cuyo «visto» se va a leer." : "Jellyfin no tiene usuarios.");
    } catch (e) { setAviso((e as Error).message); }
    setOcupado(false);
  };
  const elegirUsuario = async (id: string) => {
    const u = usuarios.find((x) => x.id === id); if (!u) return;
    setSt(await api.jellyfinGuardar({ usuarioId: u.id, usuarioNombre: u.nombre })); setBibs([]); await cargarBibs();
  };
  const marcar = async (id: string, on: boolean) => {
    const ahora = new Set(st?.bibliotecas ?? []); if (on) ahora.add(id); else ahora.delete(id);
    setSt(await api.jellyfinGuardar({ bibliotecas: [...ahora] }));
  };
  const traer = async () => { try { setAviso(null); setProg(await api.jellyfinTraer()); } catch (e) { setAviso((e as Error).message); } };
  return (
    <section className="card">
      <h2>Jellyfin</h2>
      <p className="muted small">Trae lo que has visto en Jellyfin (con su fecha, solo si aquí no lo tenías) y lo que hay en las bibliotecas que elijas sin ver, que entra como «Pendiente». Si vuelves a ver algo, se anota «La he vuelto a ver». Nunca escribe nada en Jellyfin. Se cruza por el id de TMDB.</p>
      <label>Dirección en casa<input value={casa} onChange={(e) => setCasa(e.target.value)} placeholder="http://192.168.1.10:8096" autoComplete="off" /></label>
      <label>Dirección fuera de casa<input value={fuera} onChange={(e) => setFuera(e.target.value)} placeholder="https://jellyfin.tudominio.es" autoComplete="off" /></label>
      <label>Clave de API {st?.tieneClave ? "(guardada; escribe otra para cambiarla)" : "(Panel → Claves de API)"}<input type="password" value={clave} onChange={(e) => setClave(e.target.value)} autoComplete="off" /></label>
      <div className="row"><button className="primary pill-strong" disabled={ocupado || (!casa.trim() && !fuera.trim()) || (!st?.tieneClave && !clave.trim())} onClick={conectar}>{st?.usuarioId ? "Volver a conectar" : "Conectar"}</button></div>
      {(usuarios.length > 1 || st?.usuarioId) && (
        <label>Usuario
          <select value={st?.usuarioId ?? ""} disabled={usuarios.length < 2} onChange={(e) => elegirUsuario(e.target.value)}>
            {!st?.usuarioId && <option value="">Elegir…</option>}
            {usuarios.length ? usuarios.map((u) => <option key={u.id} value={u.id}>{u.nombre}</option>) : <option value={st?.usuarioId}>{st?.usuarioNombre}</option>}
          </select>
        </label>
      )}
      {bibs.length > 0 && (
        <>
          <h3>Bibliotecas a sincronizar</h3>
          {bibs.map((b) => (
            <label key={b.id} className="check"><input type="checkbox" checked={!!st?.bibliotecas.includes(b.id)} onChange={(e) => marcar(b.id, e.target.checked)} /> {b.nombre} <span className="muted small">· {b.tipo === "tv" ? "Series" : "Películas"}</span></label>
          ))}
          <label className="check"><input type="checkbox" checked={st?.auto ?? true} onChange={async (e) => setSt(await api.jellyfinGuardar({ auto: e.target.checked }))} /> Sincronizar solo cada 6 horas</label>
          <div className="row"><button className="primary pill-strong" disabled={prog?.estado === "corriendo" || !st?.bibliotecas.length} onClick={traer}>Sincronizar ahora</button></div>
          {!!st?.ultima && <p className="muted small">Última vez: {new Date(st.ultima).toLocaleString("es-ES")}</p>}
        </>
      )}
      {prog?.estado === "corriendo" && <p className="small">{prog.mensaje} {prog.hechos}/{prog.total}</p>}
      {prog?.estado === "listo" && <p className="small">Listo: {prog.nuevos} nuevos, {prog.actualizados} actualizados{prog.sinId ? `, ${prog.sinId} sin id de TMDB (se saltan)` : ""}.</p>}
      {prog?.estado === "error" && <p className="small error">{prog.mensaje}</p>}
      {prog?.detalle && <p className="muted small">{prog.detalle}</p>}
      {aviso && <p className="small">{aviso}</p>}
    </section>
  );
}

/** Ajustes → General: conectar Trakt (código de dispositivo), traer lo ya visto y puntuado, y enviar lo nuevo. Todo desde el servidor. */
function TraktCard() {
  const [st, setSt] = useState<EstadoTrakt | null>(null);
  const [id, setId] = useState("");
  const [sec, setSec] = useState("");
  const [cod, setCod] = useState<CodigoTrakt | null>(null);
  const [prog, setProg] = useState<ProgresoTrakt | null>(null);
  const [aviso, setAviso] = useState<string | null>(null);
  const cargar = () => api.trakt().then(setSt, () => setSt(null));
  useEffect(() => { cargar(); api.traktProgreso().then((p) => p.estado === "corriendo" && setProg(p), () => {}); }, []);

  // Esperar a que apruebes el código en trakt.tv/activate
  useEffect(() => {
    if (!cod) return;
    let vivo = true;
    const t = setInterval(async () => {
      try {
        const r = await api.traktSondear(cod.device_code);
        if (!vivo || r.estado === "pendiente") return;
        setCod(null);
        setAviso(r.estado === "ok" ? `Conectado como ${r.usuario || "tu usuario"}.` : r.estado === "denegado" ? "Has rechazado la conexión en Trakt." : "El código ha caducado: vuelve a pedir otro.");
        cargar();
      } catch (e) { if (vivo) { setCod(null); setAviso((e as Error).message); } }
    }, Math.max(3, cod.interval) * 1000);
    return () => { vivo = false; clearInterval(t); };
  }, [cod]);

  // Botón «Comprobar ya»: pregunta a Trakt ahora mismo, sin esperar al sondeo
  const comprobar = async () => {
    if (!cod) return;
    try {
      const r = await api.traktSondear(cod.device_code);
      if (r.estado === "pendiente") { setAviso("Todavía no está autorizado. Escribe el código en Trakt y vuelve a comprobar."); return; }
      setCod(null);
      setAviso(r.estado === "ok" ? `Conectado como ${r.usuario || "tu usuario"}.` : r.estado === "denegado" ? "Has rechazado la conexión en Trakt." : "El código ha caducado: pide otro.");
      cargar();
    } catch (e) { setAviso((e as Error).message); }
  };
  const copiar = async () => {
    if (!cod) return;
    try { await navigator.clipboard.writeText(cod.user_code); setAviso("Código copiado."); }
    catch { setAviso("No he podido copiarlo: selecciónalo a mano."); }
  };

  useEffect(() => { if (prog?.estado === "listo") cargar(); }, [prog?.estado]);

  // Seguir el progreso de «Traer de Trakt»
  useEffect(() => {
    if (prog?.estado !== "corriendo") return;
    const t = setInterval(() => api.traktProgreso().then(setProg, () => {}), 1500);
    return () => clearInterval(t);
  }, [prog?.estado]);

  const guardar = async (a: string, b: string) => { try { setSt(await api.traktApp(a, b)); setId(""); setSec(""); setAviso(a ? "Datos guardados." : "Trakt desconectado y datos borrados."); } catch (e) { setAviso((e as Error).message); } };
  const conectar = async () => { try { setAviso(null); setCod(await api.traktCodigo()); } catch (e) { setAviso((e as Error).message); } };
  const [qSerie, setQSerie] = useState("");
  const [resSerie, setResSerie] = useState<string[] | null>(null);
  const comprobarSerie = async () => { try { setResSerie(await api.traktComprobar(qSerie)); } catch (e) { setResSerie([(e as Error).message]); } };
  const traer = async () => { try { setAviso(null); setProg(await api.traktTraer()); } catch (e) { setAviso((e as Error).message); } };
  return (
    <section className="card">
      <h2>Trakt</h2>
      <p className="muted small">Trae lo que ya tienes visto y puntuado en Trakt (con la fecha en que lo viste) y manda a Trakt lo nuevo que marques aquí. Mementos nunca borra nada de Trakt, salvo una nota que quites.</p>
      {!st?.tieneApp && (
        <ol className="muted small pasos">
          <li>Entra en <a href="https://trakt.tv/oauth/applications/new" target="_blank" rel="noreferrer">trakt.tv/oauth/applications/new</a> con tu cuenta.</li>
          <li>Ponle de nombre «Mementos», y en «Redirect uri» escribe <code>urn:ietf:wg:oauth:2.0:oob</code>. Deja lo demás y guarda.</li>
          <li>Copia el «Client ID» y pégalo aquí. El «Client Secret» no hace falta: las apps nuevas de Trakt no lo tienen (usan PKCE). Solo si tu app antigua lo muestra, pégalo también.</li>
        </ol>
      )}
      <p className="small">{st === null ? "" : st.conectado ? `✓ Conectado${st.usuario ? ` como ${st.usuario}` : ""}.` : st.tieneApp ? "Datos guardados; falta conectar." : "Aún no hay datos de la aplicación."}</p>
      {!st?.tieneApp && (
        <>
          <label>Client ID<input value={id} onChange={(e) => setId(e.target.value)} autoComplete="off" /></label>
          <label>Client Secret (solo si tu app lo tiene)<input type="password" value={sec} onChange={(e) => setSec(e.target.value)} autoComplete="off" /></label>
          <div className="row"><button className="primary pill-strong" disabled={!id.trim()} onClick={() => guardar(id, sec)}>Guardar</button></div>
        </>
      )}
      {st?.tieneApp && !st.conectado && !cod && <div className="row"><button className="primary pill-strong" onClick={conectar}>Conectar con Trakt</button></div>}
      {cod && (
        <div className="card-interior">
          <p>Abre <a href={cod.verification_url} target="_blank" rel="noreferrer">{cod.verification_url}</a> y escribe este código:</p>
          <p className="codigo-trakt">{cod.user_code}</p>
          <p className="muted small">Esperando a que lo apruebes… (caduca en {Math.round(cod.expires_in / 60)} minutos)</p>
          <div className="row" style={{ flexWrap: "wrap", gap: 8 }}>
            <button className="glass-btn glass pill" onClick={copiar}>Copiar código</button>
            <button className="primary pill-strong" onClick={() => window.open(cod.verification_url, "_blank", "noopener")}>Abrir Trakt</button>
            <button className="glass-btn glass pill" onClick={comprobar}>Comprobar ya</button>
            <button className="glass-btn glass pill" onClick={() => { setCod(null); conectar(); }}>Pedir otro código</button>
            <button className="glass-btn glass pill" onClick={() => setCod(null)}>Cancelar</button>
          </div>
        </div>
      )}
      {st?.conectado && (
        <div className="row">
          <button className="primary pill-strong" disabled={prog?.estado === "corriendo"} onClick={traer}>Sincronizar ahora</button>
          <button className="glass-btn glass pill" onClick={async () => { setSt(await api.traktDesconectar()); setAviso("Trakt desconectado."); }}>Desconectar</button>
        </div>
      )}
      {st?.conectado && <p className="muted small">Se sincroniza solo cada 6 horas. {st.ultima ? `Última vez: ${new Date(st.ultima).toLocaleString("es-ES")}.` : "Todavía no se ha sincronizado."}</p>}
      {st?.conectado && st.envio && <p className="muted small">Último envío: {st.envio}</p>}
      {prog && prog.estado !== "libre" && (
        <p className="small">
          {prog.estado === "corriendo" ? `${prog.mensaje || "Trayendo…"} ${prog.total ? `${prog.hechos}/${prog.total}` : ""}`
            : prog.estado === "listo" ? `Hecho: ${prog.nuevos} nuevas, ${prog.actualizados} actualizadas${prog.sinId ? `, ${prog.sinId} sin id de TMDB (no se pueden traer)` : ""}.`
            : `Error: ${prog.mensaje}`}
        </p>
      )}
      {prog?.detalle && <p className="muted small">{prog.detalle}</p>}
      {st?.conectado && (
        <details>
          <summary className="small">Comprobar una serie (diagnóstico)</summary>
          <div className="row"><input value={qSerie} onChange={(e) => setQSerie(e.target.value)} placeholder="Título, p. ej. Los años nuevos" /><button className="glass-btn glass pill" onClick={comprobarSerie}>Comprobar</button></div>
          {resSerie?.map((l, i) => <p key={i} className="muted small">{l}</p>)}
        </details>
      )}
      {st?.tieneApp && <div className="row"><button className="link" onClick={() => guardar("", "")}>Borrar los datos de Trakt</button></div>}
      {aviso && <p className="muted small">{aviso}</p>}
      <p className="muted small">Para ponerles título y carátula en español, Mementos usa TMDB: configura antes su clave. Los datos de Trakt se guardan cifrados en el servidor; la app de Android tiene los suyos.</p>
    </section>
  );
}


/** Importar y exportar OPML (antes estaba en la pantalla de podcasts). */
function OpmlCard() {
  const fichero = useRef<HTMLInputElement>(null);
  const [opml, setOpml] = useState<{ texto: string; nombre: string } | null>(null);
  const [busy, setBusy] = useState(false);
  const elegir = async (f: File | undefined) => {
    if (!f) return;
    setOpml({ texto: await f.text(), nombre: "" });
    if (fichero.current) fichero.current.value = "";
  };
  const importar = async () => {
    if (!opml) return;
    setBusy(true);
    try {
      const r = await api.importarOpml(opml.texto, opml.nombre.trim() || undefined);
      notify(`Importados ${r.añadidos} podcasts${r.fallidos.length ? `. No se pudieron leer ${r.fallidos.length}` : ""}`);
      setOpml(null);
    } catch (e) { notify((e as Error).message); }
    setBusy(false);
  };
  return (
    <div>
      <h3>OPML</h3>
      <p className="muted small">Lleva tus podcasts a otra aplicación o tráelos de ella.</p>
      <div className="row-actions">
        <button className="glass-btn glass pill" onClick={() => fichero.current?.click()} disabled={busy}>Importar OPML</button>
        <a className="glass-btn glass pill" href="/api/opml" download>Exportar OPML</a>
        <input ref={fichero} type="file" accept=".opml,.xml,text/xml,text/x-opml,application/xml" hidden onChange={(e) => elegir(e.target.files?.[0])} />
      </div>
      {opml && (
        <div className="opml-importar">
          <p>Se añadirán los podcasts del fichero que aún no tengas.</p>
          <label>Guardarlos también como lista (opcional)
            <input placeholder="Nombre de la lista" value={opml.nombre} onChange={(e) => setOpml({ ...opml, nombre: e.target.value })} />
          </label>
          <div className="row-actions">
            <button className="primary pill-strong" onClick={importar} disabled={busy}>{busy ? "Importando…" : "Importar"}</button>
            <button className="glass-btn glass pill" onClick={() => setOpml(null)}>Cancelar</button>
          </div>
        </div>
      )}
    </div>
  );
}

/** Copia de seguridad: automática en el servidor, a la hora (y día, si es semanal) que elijas, con «Hacer ahora» e «Importar copia». Siempre incluye el diario. */
function CopiaAutoCard() {
  const [a, setA] = useState<AjustesCopia | null>(null);
  const [carpeta, setCarpeta] = useState("");
  const [busy, setBusy] = useState(false);
  const [importando, setImportando] = useState(false);
  const fichero = useRef<HTMLInputElement>(null);
  useEffect(() => { api.copiaAuto().then((x) => { setA(x); setCarpeta(x.carpeta); }, () => {}); }, []);
  if (!a) return null;
  const guardar = (b: Partial<{ frecuencia: number; hora: number; dia: number; carpeta: string }>) => api.copiaAutoGuardar(b).then((x) => { setA(x); setCarpeta(x.carpeta); }, (e) => notify((e as Error).message));
  const ahora = async () => { setBusy(true); try { const r = await api.copiaAutoAhora(); setA(r); notify(`Copia guardada: ${r.fichero}`); } catch (e) { notify((e as Error).message); } setBusy(false); };
  const importar = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0];
    e.target.value = "";
    if (!f) return;
    if (!(await confirmar({ titulo: "¿Importar esta copia?", texto: "Se vuelven a seguir los podcasts que falten y cada episodio queda como en la copia: posición, escuchado y corazón. El diario de series y películas se añade sin duplicar.", aceptar: "Importar" }))) return;
    setImportando(true);
    try {
      const r = await api.importarCopia(JSON.parse(await f.text()));
      notify(`Importado: ${r.podcasts} podcasts y ${r.episodios} episodios${r.fallidos.length ? `. No se pudieron seguir: ${r.fallidos.join(", ")}` : ""}`);
    } catch (err) { notify(`No se pudo importar: ${(err as Error).message}`); }
    setImportando(false);
  };
  const DIAS = ["Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"];
  return (
    <section className="card">
      <h2>Copia de seguridad</h2>
      <p className="muted small">El servidor guarda solo una copia con todo (podcasts, escuchas, música, <b>y siempre el diario de series y películas</b>) y conserva las 14 últimas.
        Es el mismo formato que la copia de la app de Android, que tiene la suya, independiente. Para llevarla a Google Drive, pon como carpeta una que ya se sincronice con Drive (por ejemplo montada con rclone).</p>
      <label>Cada cuánto
        <select value={a.frecuencia} onChange={(e) => guardar({ frecuencia: Number(e.target.value) })}>
          <option value={0}>Nunca</option><option value={1}>Cada día</option><option value={7}>Cada semana</option>
        </select>
      </label>
      {a.frecuencia !== 0 && (
        <div className="row-actions">
          <label>A las
            <select value={a.hora} onChange={(e) => guardar({ hora: Number(e.target.value) })}>
              {Array.from({ length: 24 }, (_, h) => <option key={h} value={h}>{String(h).padStart(2, "0")}:00</option>)}
            </select>
          </label>
          {a.frecuencia === 7 && (
            <label>El
              <select value={a.dia} onChange={(e) => guardar({ dia: Number(e.target.value) })}>
                {DIAS.map((n, i) => <option key={n} value={i + 1}>{n}</option>)}
              </select>
            </label>
          )}
        </div>
      )}
      <label>Carpeta (en el servidor)
        <input value={carpeta} onChange={(e) => setCarpeta(e.target.value)} onBlur={() => carpeta.trim() && carpeta !== a.carpeta && guardar({ carpeta })} />
      </label>
      <p className="muted small">{a.ultima ? `Última copia: ${new Date(a.ultima).toLocaleString("es-ES")}` : "Aún no se ha hecho ninguna."}{a.ultimoError && <span className="error"> · Error: {a.ultimoError}</span>}</p>
      <div className="row-actions">
        <button className="glass-btn glass pill" onClick={ahora} disabled={busy}>{busy ? "Guardando…" : "Hacer ahora"}</button>
        <button className="glass-btn glass pill" onClick={() => fichero.current?.click()} disabled={importando}>{importando ? "Importando…" : "Importar copia"}</button>
        <input ref={fichero} type="file" accept="application/json,.json" hidden onChange={importar} />
      </div>
    </section>
  );
}

/** Ajustes → Libros: importar de Calibre-Web (OPDS) y clave opcional de Google Books. El servidor guarda la contraseña cifrada; no va en las copias. */
function LibrosCard() {
  const [c, setC] = useState<import("../api").AjustesCalibre | null>(null);
  const [url, setUrl] = useState(""); const [fuera, setFuera] = useState(""); const [usuario, setUsuario] = useState(""); const [clave, setClave] = useState("");
  const [auto, setAuto] = useState(0); const [aviso, setAviso] = useState<string | null>(null); const [busy, setBusy] = useState(false);
  const [gb, setGb] = useState<boolean | null>(null); const [gbClave, setGbClave] = useState("");
  const poner = (x: import("../api").AjustesCalibre) => { setC(x); setUrl(x.url); setFuera(x.urlFuera); setUsuario(x.usuario); setAuto(x.auto); };
  useEffect(() => { api.calibre().then(poner, () => {}); api.googleBooks().then((g) => setGb(g.tieneClave), () => {}); }, []);
  const guardar = async () => { const r = await api.calibreGuardar({ url, url_fuera: fuera, usuario, auto, ...(clave ? { clave } : {}) }); setClave(""); poner(r); return r; };
  const importar = async () => {
    setBusy(true); setAviso(null);
    try { await guardar(); const r = await api.calibreImportar(); setAviso(`${r.total} libros en Calibre-Web: ${r.nuevos} nuevos, ${r.existentes} ya estaban.${r.avisos.length ? " " + r.avisos.join(" ") : ""}`); api.calibre().then(poner, () => {}); }
    catch (e) { setAviso((e as Error).message); }
    setBusy(false);
  };
  return (
    <>
      <section className="card">
        <h2>Calibre-Web</h2>
        <p className="muted small">Importa tu biblioteca de Calibre-Web (por su catálogo OPDS). Solo añade los libros que falten: los leídos entran como «Leído» sin fecha, el resto como «Quiero leer». Lo que ya tengas (notas, fechas, comentarios) no se toca.</p>
        <label>Dirección en casa<input value={url} onChange={(e) => setUrl(e.target.value)} placeholder="http://192.168.1.10:8083" /></label>
        <label>Dirección fuera de casa<input value={fuera} onChange={(e) => setFuera(e.target.value)} placeholder="https://libros.tudominio.es" /></label>
        <label>Usuario<input value={usuario} onChange={(e) => setUsuario(e.target.value)} autoComplete="off" /></label>
        <label>Contraseña<input type="password" value={clave} onChange={(e) => setClave(e.target.value)} placeholder={c?.tieneClave ? "•••••••• (deja vacío para no cambiarla)" : ""} autoComplete="off" /></label>
        <label>Importar solo
          <select value={auto} onChange={(e) => setAuto(Number(e.target.value))}><option value={0}>A mano</option><option value={7}>Cada semana</option><option value={30}>Cada mes</option></select>
        </label>
        <div className="row">
          <button className="primary pill-strong" disabled={busy || (!url.trim() && !fuera.trim())} onClick={importar}>Importar ahora</button>
          <button className="glass-btn glass pill" disabled={busy} onClick={() => guardar().then(() => setAviso("Guardado."), (e) => setAviso((e as Error).message))}>Guardar</button>
        </div>
        {aviso && <p className="muted small">{aviso}</p>}
        {c && c.ultima > 0 && <p className="muted small">Última importación: {new Date(c.ultima).toLocaleString("es-ES")}. {c.ultimoDetalle}</p>}
        <p className="muted small">Cada sitio guarda lo suyo: esta es la configuración del servidor; la app de Android tiene la suya en su Ajustes. La contraseña no va en las copias.</p>
      </section>
      <section className="card">
        <h2>Buscar libros (Google Books)</h2>
        <p className="muted small">Para buscar libros conviene poner una clave gratuita de Google Books: sin ella Google suele rechazar las búsquedas (error 429) y solo salen los resultados de Open Library.</p>
        <p className="small"><strong>Cómo conseguirla:</strong></p>
        <ol className="small">
          <li>Entra en <a href="https://console.cloud.google.com" target="_blank" rel="noreferrer">console.cloud.google.com</a> con tu cuenta de Google y crea un proyecto.</li>
          <li>Busca «Books API» y pulsa «Habilitar».</li>
          <li>Ve a «Credenciales» → «Crear credenciales» → «Clave de API».</li>
          <li>En «Restricciones de API» marca «Restringir clave» y elige solo «Books API». Si no sale en la lista, falta el paso 2.</li>
          <li>En «Restricciones de aplicaciones» deja «Ninguna»: si eliges Android o direcciones IP, la búsqueda deja de funcionar.</li>
          <li>Copia la clave y pégala aquí. Puede tardar unos minutos en empezar a valer. Con la sincronización, basta ponerla en un sitio.</li>
        </ol>
        <p className="small">{gb === null ? "" : gb ? "✓ Hay una clave guardada." : "Sin clave."}</p>
        <label>Clave de Google Books<input type="password" value={gbClave} onChange={(e) => setGbClave(e.target.value)} autoComplete="off" /></label>
        <div className="row">
          <button className="primary pill-strong" disabled={!gbClave.trim()} onClick={() => api.googleBooksClave(gbClave).then((r) => { setGb(r.tieneClave); setGbClave(""); })}>Guardar clave</button>
          {gb && <button className="glass-btn glass pill" onClick={() => api.googleBooksClave("").then((r) => setGb(r.tieneClave))}>Borrar clave</button>}
        </div>
      </section>
    </>
  );
}
