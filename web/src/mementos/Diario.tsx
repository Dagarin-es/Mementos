// El diario de Mementos: la Agenda (línea de tiempo), el Álbum (las fotos de cada día, con o sin tablero de corcho)
// y el mes con sus cifras. Misma pieza en la web y en la app (WebView).
import { Baul } from "./Baul";
import { useEffect, useLayoutEffect, useMemo, useRef, useState, type CSSProperties, type ReactNode } from "react";
import type { Datos } from "./calculo";
import { CLASES, cifrasMes, diasDe, minutos, type Clase, type Destino, type Dias, type Entrada, type Sonada, limitarNota, NOTA_MAX } from "./diario";
import type { Fuente } from "./Pantalla";
import "./diario.css";

export interface PuertoDiario {
  guardarNota(dia: string, texto: string): void;
  /** Un episodio suena y abre el reproductor; una serie, película, libro o pódcast abre su ficha. */
  abrir(destino: Destino): void;
  /** Pone a sonar una canción del diario y abre el reproductor. */
  sonar(cancion: { id: string; titulo: string; artista: string }): void;
  /** Hay algo abierto encima (el mes o una ficha): el «atrás» del móvil tiene que cerrarlo. */
  hondo?(si: boolean): void;
}

const iso = (f: Date) => `${f.getFullYear()}-${String(f.getMonth() + 1).padStart(2, "0")}-${String(f.getDate()).padStart(2, "0")}`;
const fechaDe = (d: string) => { const [a, m, x] = d.split("-").map(Number); return new Date(a, m - 1, x || 1); };
const mayus = (s: string) => s.charAt(0).toUpperCase() + s.slice(1);
const nombreDia = (d: string) => {
  const hoy = new Date();
  if (d === iso(hoy)) return "Hoy";
  if (d === iso(new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() - 1))) return "Ayer";
  const f = fechaDe(d);
  return `${mayus(f.toLocaleDateString("es-ES", { weekday: "long" }))} ${f.getDate()}`;
};
const mesDe = (d: string) => fechaDe(d).toLocaleDateString("es-ES", { month: "long", ...(fechaDe(d).getFullYear() === new Date().getFullYear() ? {} : { year: "numeric" }) });
const totalDia = (l: Entrada[]) => l.reduce((a, e) => a + e.min, 0);

const leer = <T,>(k: string, d: T): T => { try { const v = localStorage.getItem(k); return v === null ? d : (JSON.parse(v) as T); } catch { return d; } };
const guardar = (k: string, v: unknown) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* sin almacenamiento */ } };

const trazo = (d: ReactNode, t = 22) => <svg viewBox="0 0 24 24" width={t} height={t} fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{d}</svg>;
const DIBUJOS: Record<Clase, ReactNode> = {
  p: <><path d="M12 3a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3z" /><path d="M5 11a7 7 0 0 0 14 0M12 18v3" /></>,
  m: <><path d="M9 18V5l11-2v13" /><circle cx="6" cy="18" r="3" /><circle cx="17" cy="16" r="3" /></>,
  s: <><rect x="3" y="7" width="18" height="12" rx="2" /><path d="M8 3l4 4 4-4" /></>,
  f: <><rect x="3" y="4" width="18" height="16" rx="2" /><path d="M7 4v16M17 4v16M3 9h4M3 15h4M17 9h4M17 15h4" /></>,
  l: <path d="M3 5c3-1 6-1 9 1 3-2 6-2 9-1v14c-3-1-6-1-9 1-3-2-6-2-9-1zM12 6v14" />,
};
const Dibujo = ({ c, t }: { c: Clase; t?: number }) => <>{trazo(DIBUJOS[c], t)}</>;
const CALENDARIO = trazo(<><rect x="3" y="5" width="18" height="16" rx="2" /><path d="M3 10h18M8 3v4M16 3v4" /></>, 19);
const TABLERO = trazo(<><rect x="3" y="4" width="18" height="16" rx="2" /><path d="M6.5 11h4v5h-4zM13.5 11h4v5h-4z" /><circle cx="8.5" cy="8" r="1" /><circle cx="15.5" cy="8" r="1" /></>, 23);

/** La carátula; si no hay (o no carga), un recuadro del color de su tipo con su dibujo. */
function Caratula({ e, clase, src }: { e?: Entrada; clase: Clase; src?: string | null }) {
  const url = src !== undefined ? src : e?.imagen;
  const [fallo, setFallo] = useState<{ url: string; n: number }>({ url: "", n: 0 });
  const n = fallo.url === url ? fallo.n : 0;
  // El servidor de música rechaza portadas cuando se le piden muchas de golpe: se vuelve a intentar un par de veces
  const espera = useRef<number>(undefined);
  useEffect(() => () => clearTimeout(espera.current), []);
  const reintentar = () => {
    if (!url) return;
    if (!/^(\/|https?:)/.test(url)) { setFallo({ url, n: 3 }); return; }
    espera.current = window.setTimeout(() => setFallo({ url, n: n + 1 }), 700 * (n + 1) + Math.random() * 600);
  };
  return (
    <span className={`md-foto md-f-${clase}`}>
      <Dibujo c={clase} t={30} />
      {url && n < 3 && <img key={n} src={n ? `${url}${url.includes("?") ? "&" : "?"}r=${n}` : url} alt="" loading="lazy" onError={reintentar} />}
    </span>
  );
}

/** Una chincheta clavada de lado: cabeza y aguja van en el mismo eje y se inclina entera sobre la punta. */
const Chincheta = ({ color, giro }: { color: string; giro: number }) => (
  <svg className="md-chincheta" width="34" height="40" viewBox="0 0 34 40" aria-hidden="true">
    <ellipse cx={16 - giro / 5} cy="32" rx="8" ry="3" fill="#000" opacity=".22" /><ellipse cx={16 - giro / 14} cy="32" rx="3.5" ry="1.6" fill="#000" opacity=".4" />
    <g transform={`rotate(${giro} 16 32)`}>
      <path d="M16 22L16 32" stroke="#8d949c" strokeWidth="2.4" strokeLinecap="round" /><path d="M15.6 22L15.6 31" stroke="#f1f3f5" strokeWidth=".8" />
      <ellipse cx="16" cy="21" rx="10" ry="5" fill={color} /><ellipse cx="16" cy="21" rx="10" ry="5" fill="#000" opacity=".28" /><ellipse cx="16" cy="19.5" rx="9" ry="3.8" fill={color} />
      <path d="M11 10Q14 15 12 20Q16 22.5 20 20Q18 15 21 10Z" fill={color} /><path d="M17 11Q17.5 16 17 21Q19 21 20 20Q18 15 21 10Z" fill="#000" opacity=".25" />
      <ellipse cx="16" cy="9.5" rx="10" ry="6" fill={color} /><ellipse cx="16" cy="9.5" rx="10" ry="6" fill="none" stroke="#000" strokeOpacity=".25" />
      <ellipse cx="12.5" cy="7.3" rx="3.8" ry="2" fill="#fff" opacity=".75" transform="rotate(-18 12.5 7.3)" />
    </g>
  </svg>
);
/** Cada chincheta hacia un lado: fijo según su sitio, para que no cambie al redibujar. */
const INCLINACIONES = [-28, 21, -13, 31, 14, -34, 25];
const CHINCHETAS = ["#DC2626", "#2563EB", "#F0B33C", "#16A34A"];
const GIROS = [-3, 2.5, 2, -2];

/** El corcho: ruido dibujado, igual en el navegador y en el WebView. */
const Corcho = () => (
  <div className="md-corcho" aria-hidden="true">
    <svg width="100%" height="100%">
      <defs>
        <filter id="md-k1" x="0" y="0" width="100%" height="100%"><feTurbulence type="fractalNoise" baseFrequency=".22" numOctaves="3" seed="3" /><feColorMatrix values="0 0 0 0 0.3 0 0 0 0 0.15 0 0 0 0 0.04 4 0 0 0 -1.7" /></filter>
        <filter id="md-k2" x="0" y="0" width="100%" height="100%"><feTurbulence type="fractalNoise" baseFrequency=".35" numOctaves="3" seed="11" /><feColorMatrix values="0 0 0 0 0.93 0 0 0 0 0.74 0 0 0 0 0.48 4 0 0 0 -1.8" /></filter>
        <filter id="md-k3" x="0" y="0" width="100%" height="100%"><feTurbulence type="fractalNoise" baseFrequency=".8" numOctaves="3" seed="7" /><feColorMatrix values="0 0 0 0 0.18 0 0 0 0 0.08 0 0 0 0 0.02 3 0 0 0 -1.45" /></filter>
      </defs>
      <rect width="100%" height="100%" fill="#b9834c" /><rect width="100%" height="100%" filter="url(#md-k1)" /><rect width="100%" height="100%" filter="url(#md-k2)" /><rect width="100%" height="100%" filter="url(#md-k3)" />
    </svg>
  </div>
);

/** La nota del día, escrita a mano. Se guarda sola al dejar de escribir o al cambiar de día. */
function Nota({ dia, texto, guardarNota, corcho }: { dia: string; texto: string; guardarNota: (t: string) => void; corcho: boolean }) {
  const [t, setT] = useState(texto);
  const pendiente = useRef<string | null>(null);
  const reloj = useRef(0);
  const volcar = () => { clearTimeout(reloj.current); if (pendiente.current !== null) { guardarNota(pendiente.current); pendiente.current = null; } };
  const ref = useRef(volcar);
  ref.current = volcar;
  useEffect(() => {
    const ya = () => ref.current();
    document.addEventListener("visibilitychange", ya);
    return () => { document.removeEventListener("visibilitychange", ya); ya(); };
  }, []);
  useEffect(() => { if (pendiente.current === null) setT(texto); }, [texto]);
  const caja = useRef<HTMLTextAreaElement>(null);
  // Siempre sin barra: la letra encoge lo justo para caber en dos líneas; una nota antigua más larga crece y se ve entera.
  useLayoutEffect(() => {
    const c = caja.current;
    if (!c) return;
    const ajustar = () => {
      const probar = (px: number) => { c.style.fontSize = `${px}px`; c.style.height = "0px"; return c.scrollHeight; };
      let px = 21;
      let h = probar(px);
      while (px > 15 && h > px * 2.2 + 2) h = probar(--px);
      if (h > px * 2.2 + 2) h = probar((px = 21));
      c.style.height = `${Math.max(h, Math.ceil(px * 2.2))}px`;
    };
    ajustar();
    let ancho = c.clientWidth;
    const mirar = new ResizeObserver(() => { if (c.clientWidth !== ancho) { ancho = c.clientWidth; ajustar(); } });
    mirar.observe(c);
    document.fonts?.ready.then(ajustar);
    return () => mirar.disconnect();
  }, [t]);
  return (
    <label className="md-notadia">
      {corcho ? <Chincheta color="#1F9D55" giro={-19} /> : <span className="md-cinta" aria-hidden="true" />}
      <textarea ref={caja} aria-label={`Nota del ${dia}`} rows={2} value={t} placeholder="Apunta algo de este día…"
        onChange={(e) => { const v = limitarNota(e.target.value, t); if (v === t) return; setT(v); pendiente.current = v; clearTimeout(reloj.current); reloj.current = window.setTimeout(() => ref.current(), 800); }} onBlur={() => ref.current()} />
      {t.length >= NOTA_MAX - 15 && t.length <= NOTA_MAX && <small className="md-quedan">{NOTA_MAX - t.length}</small>}
    </label>
  );
}

function Ficha({ e, cerrar, abrir, sonar }: { e: Entrada; cerrar: () => void; abrir: (d: Destino) => void; sonar: (c: Sonada) => void }) {
  return (
    <div className="md-velo" onClick={cerrar}>
      <div className="md-ficha" role="dialog" aria-label={e.titulo} onClick={(x) => x.stopPropagation()}>
        <div className="md-ficha-arriba">
          <Caratula e={e} clase={e.clase} />
          <div>
            <strong>{e.titulo}</strong>
            <p>{e.detalle}{e.hora ? ` · ${e.hora}` : ""}</p>
            <div className="md-botones">
              {e.destino && <button type="button" className="md-principal" onClick={() => abrir(e.destino!)}>Abrir ficha</button>}
              <button type="button" className="md-secundario" onClick={cerrar}>Cerrar</button>
            </div>
          </div>
        </div>
        {e.canciones && (
          <ul className="md-canciones">
            {e.canciones.map((c) => (
              <li key={`${c.titulo}|${c.artista}`}><button type="button" onClick={() => sonar(c)} aria-label={`Escuchar ${c.titulo}`}><Caratula clase="m" src={c.caratula} /><span><b>{c.titulo}</b><small>{c.artista}{c.spotify && <i className="md-sp">Spotify</i>}</small></span>{c.veces > 1 && <em>×{c.veces}</em>}</button></li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}

/** Desde cuándo se ha leído: dos meses y, si se va hacia atrás, medio año, dos años y todo. */
const ALCANCES = [2, 6, 24, 0];
const desdeDe = (alcance: number) => { const h = new Date(); return ALCANCES[alcance] ? new Date(h.getFullYear(), h.getMonth() - ALCANCES[alcance] + 1, 1).getTime() : 1; };

export function Diario({ fuente, puerto, vista, verAlbum, botonArriba }: {
  fuente: Fuente; puerto: PuertoDiario; vista: "agenda" | "album"; verAlbum: () => void;
  /** Dónde se pone el botón del tablero (la fila de pestañas). */
  botonArriba: (boton: ReactNode) => ReactNode;
}) {
  const [alcance, setAlcance] = useState(0);
  const [datos, setDatos] = useState<Datos | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notas, setNotas] = useState<Record<string, string>>({});
  const [abierta, setAbierta] = useState<Entrada | null>(null);
  const [mes, setMes] = useState<string | null>(null);
  const [dia, setDia] = useState<string>(() => {
    const v = leer<{ d: string; en: number } | null>("mementos-dia", null);
    return v && Date.now() - v.en < 600_000 ? v.d : "";
  });
  const [corcho, setCorcho] = useState(() => leer("mementos-corcho", true));
  const [vuelta, setVuelta] = useState(0);
  const hoy = iso(new Date());

  // Al volver a la pantalla se relee: la nota (o lo visto) puede haber llegado desde otro sitio
  const [refresco, setRefresco] = useState(0);
  useEffect(() => {
    const alVolver = () => { if (document.visibilityState === "visible") setRefresco((n) => n + 1); };
    document.addEventListener("visibilitychange", alVolver);
    addEventListener("focus", alVolver);
    return () => { document.removeEventListener("visibilitychange", alVolver); removeEventListener("focus", alVolver); };
  }, []);
  // Lo recién escrito aquí manda sobre lo que se lea, mientras se termina de guardar
  const recientes = useRef<Record<string, { t: string; en: number }>>({});

  useEffect(() => {
    let vivo = true;
    setError(null);
    fuente(desdeDe(alcance), Date.now() + 86_400_000).then(
      (d) => { if (!vivo) return; setDatos(d); setNotas({ ...(d.notas ?? {}), ...Object.fromEntries(Object.entries(recientes.current).filter(([, r]) => Date.now() - r.en < 15_000).map(([k, r]) => [k, r.t])) }); },
      (e) => vivo && setError((e as Error).message || "No se han podido leer los datos"),
    );
    return () => { vivo = false; };
  }, [alcance, fuente, refresco]);

  const dias: Dias = useMemo(() => (datos ? diasDe(datos, desdeDe(alcance), Date.now() + 86_400_000) : {}), [datos, alcance]);
  // Los días que se pueden hojear: los que tienen algo (o una nota) y hoy, para poder escribirla
  const conAlgo = useMemo(() => {
    const desde = desdeDe(alcance);
    return [...new Set([...Object.keys(dias), ...Object.keys(notas).filter((d) => notas[d] && fechaDe(d).getTime() >= desde), hoy, ...(dia ? [dia] : [])])].sort().reverse();
  }, [dias, notas, alcance, hoy, dia]);
  const actual = dia || conAlgo[0];
  const i = conAlgo.indexOf(actual);
  const masAtras = alcance < ALCANCES.length - 1;

  const irA = (d: string) => { setDia(d); guardar("mementos-dia", { d, en: Date.now() }); setVuelta((v) => v + 1); };
  const anterior = () => { if (i >= 0 && i < conAlgo.length - 1) irA(conAlgo[i + 1]); else if (masAtras) setAlcance(alcance + 1); };
  const siguiente = () => { if (i > 0) irA(conAlgo[i - 1]); };

  // «Atrás»: primero la ficha y después el mes
  const hondo = abierta !== null || mes !== null;
  useEffect(() => { puerto.hondo?.(hondo); }, [hondo]);
  useEffect(() => () => puerto.hondo?.(false), []);
  useEffect(() => {
    const atras = () => { if (abierta) setAbierta(null); else setMes(null); };
    addEventListener("mementos-atras", atras);
    return () => removeEventListener("mementos-atras", atras);
  }, [abierta]);
  useEffect(() => { setAbierta(null); setMes(null); }, [vista]);

  const abrirMes = (d: string) => { setMes(d.slice(0, 7)); setDia(d); scrollTo(0, 0); };
  // El mes puede quedar por detrás de lo leído
  useEffect(() => { if (mes && masAtras && fechaDe(mes + "-01").getTime() < desdeDe(alcance)) setAlcance(alcance + 1); }, [mes, alcance]);

  const escribir = (d: string, t: string) => { recientes.current[d] = { t: t.trim(), en: Date.now() }; setNotas((n) => ({ ...n, [d]: t.trim() })); puerto.guardarNota(d, t); };

  const toque = useRef<{ x: number; y: number } | null>(null);
  const tablero = useRef<HTMLDivElement>(null);
  const [alto, setAlto] = useState(0);
  useEffect(() => {
    const medir = () => { const el = tablero.current; if (el) setAlto(Math.max(360, window.innerHeight - (el.getBoundingClientRect().top + scrollY) - (el.closest(".content") ? 104 : 14))); };
    medir();
    addEventListener("resize", medir);
    return () => removeEventListener("resize", medir);
  }, [vista, mes, datos, corcho]);

  if (error) return <div className="md"><p className="md-vacio">{error}</p></div>;
  if (!datos) return <div className="md md-cargando"><p className="md-vacio" role="status">Abriendo el diario…</p><div className="m-espera"><Baul /></div></div>;

  const ficha = abierta && <Ficha e={abierta} cerrar={() => setAbierta(null)} abrir={(d) => { setAbierta(null); puerto.abrir(d); }} sonar={(c) => { setAbierta(null); puerto.sonar(c); }} />;
  // Tocar una entrada va directo a lo suyo; solo se enseña el detalle si hay varias canciones que elegir o no hay a dónde ir
  const tocar = (e: Entrada) => {
    if (e.canciones?.length === 1) puerto.sonar(e.canciones[0]);
    else if (!e.canciones && e.destino) puerto.abrir(e.destino);
    else setAbierta(e);
  };
  const mas = masAtras && <button type="button" className="md-mas" onClick={() => setAlcance(alcance + 1)}>Ver meses anteriores</button>;

  if (mes) {
    const [a, m] = mes.split("-").map(Number);
    const primero = (new Date(a, m - 1, 1).getDay() + 6) % 7, total = new Date(a, m, 0).getDate();
    const c = cifrasMes(dias, mes);
    const maximo = Math.max(1, ...CLASES.map((k) => c.porClase[k.id].min));
    const saltar = (n: number) => { const f = new Date(a, m - 1 + n, 1); setMes(iso(f).slice(0, 7)); };
    const horas = (min: number) => (min >= 600 ? `${Math.round(min / 60)} h` : minutos(min));
    return (
      <div className="md">
        <div className="md-mes-cab">
          <button type="button" className="md-redondo" onClick={() => setMes(null)} aria-label="Volver">‹</button>
          <h2>{mayus(new Date(a, m - 1, 1).toLocaleDateString("es-ES", { month: "long" }))} {a}</h2>
          <button type="button" className="md-flecha" onClick={() => saltar(-1)} aria-label="Mes anterior">‹</button>
          <button type="button" className="md-flecha" onClick={() => saltar(1)} disabled={mes >= hoy.slice(0, 7)} aria-label="Mes siguiente">›</button>
        </div>
        <div className="md-rejilla">
          {["L", "M", "X", "J", "V", "S", "D"].map((x) => <span key={x} className="md-sem">{x}</span>)}
          {Array.from({ length: primero }, (_, k) => <span key={`v${k}`} />)}
          {Array.from({ length: total }, (_, k) => {
            const d = `${mes}-${String(k + 1).padStart(2, "0")}`;
            const clases = CLASES.filter((x) => dias[d]?.some((e) => e.clase === x.id));
            const hay = clases.length > 0 || !!notas[d];
            return (
              <button key={d} type="button" className={`md-casilla${d === hoy || d === dia ? " is-on" : ""}${hay ? " hay" : ""}`} disabled={!hay}
                aria-label={`${k + 1}${clases.length ? ": " + clases.map((x) => x.uno).join(", ") : ""}`} onClick={() => { setMes(null); irA(d); verAlbum(); }}>
                <b>{k + 1}</b>
                <span>{clases.map((x) => <i key={x.id} className={`md-c-${x.id}`}><Dibujo c={x.id} t={12} /></i>)}</span>
              </button>
            );
          })}
        </div>
        <div className="md-cifras">
          <div><b>{horas(c.total)}</b><span>este mes</span></div>
          <div><b>{horas(c.media)}</b><span>de media al día</span></div>
          <div><b>{c.racha} {c.racha === 1 ? "día" : "días"}</b><span>racha más larga</span></div>
        </div>
        {c.dias > 0 ? (
          <div className="md-barras">
            {CLASES.filter((k) => c.porClase[k.id].n > 0).map((k) => (
              <div key={k.id} className="md-barra">
                <i className={`md-c-${k.id}`}><Dibujo c={k.id} t={16} /></i>
                <span>{k.nombre}</span>
                <div><em className={`md-b-${k.id}`} style={{ width: `${!c.porClase[k.id].min ? 6 : Math.max(3, (c.porClase[k.id].min / maximo) * 100)}%` }} /></div>
                <small>{k.id === "l" ? `${c.porClase.l.n} ${c.porClase.l.n === 1 ? "leído" : "leídos"}` : c.porClase[k.id].min ? horas(c.porClase[k.id].min) : k.id === "f" ? `${c.porClase.f.n} ${c.porClase.f.n === 1 ? "vista" : "vistas"}` : `${c.porClase[k.id].n} ${c.porClase[k.id].n === 1 ? "día" : "días"}`}</small>
              </div>
            ))}
            {c.top && <p>Lo que más: <b>{c.top.titulo}</b> · {horas(c.top.min)}</p>}
          </div>
        ) : <p className="md-vacio">No hay nada apuntado este mes.</p>}
      </div>
    );
  }

  if (vista === "agenda") {
    const lista = conAlgo.map((d) => ({ d, items: dias[d] ?? [] })).filter((x) => x.items.length || notas[x.d]);
    return (
      <div className="md">
        {lista.length === 0 && <p className="md-vacio">Todavía no hay nada apuntado.</p>}
        {lista.map(({ d, items }) => (
          <section key={d} className="md-dia">
            <header>
              <h3>{nombreDia(d)} <small>{mesDe(d)}</small></h3>
              {totalDia(items) > 0 && <span>{minutos(totalDia(items))}</span>}
              <button type="button" onClick={() => abrirMes(d)} aria-label="Ver el mes y sus cifras" title="Ver el mes">{CALENDARIO}</button>
            </header>
            {notas[d] && <button type="button" className="md-apunte" onClick={() => { irA(d); verAlbum(); }}>{notas[d]}</button>}
            {items.map((e) => (
              <button key={e.clave} type="button" className="md-fila" onClick={() => tocar(e)}>
                <Caratula e={e} clase={e.clase} />
                <span className="md-fila-txt"><strong>{e.titulo}</strong><small>{e.detalle}</small></span>
                <span className="md-fila-fin"><i className={`md-c-${e.clase}`}><Dibujo c={e.clase} t={18} /></i>{e.hora}</span>
              </button>
            ))}
          </section>
        ))}
        {mas}
        {ficha}
      </div>
    );
  }

  const items = dias[actual] ?? [];
  const boton = (
    <button type="button" className="md-tablero-btn" aria-pressed={corcho} aria-label="Tablero de corcho" title="Tablero de corcho"
      onClick={() => { guardar("mementos-corcho", !corcho); setCorcho(!corcho); setVuelta((v) => v + 1); }}>{TABLERO}</button>
  );
  return (
    <div className="md">
      {botonArriba(boton)}
      <div ref={tablero} className={`md-tablero${corcho ? " con-corcho" : ""}`} style={{ minHeight: alto || undefined }}
        onPointerDown={(e) => { toque.current = (e.target as HTMLElement).closest("textarea") ? null : { x: e.clientX, y: e.clientY }; }}
        onPointerUp={(e) => {
          const t = toque.current;
          toque.current = null;
          if (!t) return;
          const dx = e.clientX - t.x;
          if (Math.abs(dx) > 60 && Math.abs(dx) > Math.abs(e.clientY - t.y) * 1.5) { if (dx > 0) anterior(); else siguiente(); }
        }}>
        {corcho && <><Corcho /><i className="md-marco md-m-arriba" /><i className="md-marco md-m-abajo" /><i className="md-marco md-m-izq" /><i className="md-marco md-m-der" /></>}
        <div className="md-dentro">
          <div className="md-fecha">
            <button type="button" className="md-redondo" onClick={anterior} disabled={i >= conAlgo.length - 1 && !masAtras} aria-label="Día anterior con algo">‹</button>
            <button type="button" className="md-rotulo-dia" onClick={() => abrirMes(actual)} aria-label={`${nombreDia(actual)}: ver el mes`} title="Ver el mes">
              <span className="m-mano">{nombreDia(actual)}</span>
              <small>{mesDe(actual)}{totalDia(items) > 0 ? ` · ${minutos(totalDia(items))}` : ""} {CALENDARIO}</small>
            </button>
            <button type="button" className="md-redondo" onClick={siguiente} disabled={i <= 0} aria-label="Día siguiente con algo">›</button>
          </div>
          <div className="md-polas" key={`${actual}-${vuelta}`}>
            {items.map((e, j) => (
              <button key={e.clave} type="button" className="md-pola" style={{ "--r": `${GIROS[j % 4]}deg`, animationDelay: `${Math.min(j, 8) * 0.16}s` } as CSSProperties} onClick={() => tocar(e)}>
                {corcho ? <Chincheta color={CHINCHETAS[j % 4]} giro={INCLINACIONES[j % 7]} /> : <span className="md-cinta" aria-hidden="true" />}
                <Caratula e={e} clase={e.clase} />
                <span className="md-pie">{e.titulo}</span>
                <span className="md-sub">{e.detalle}</span>
              </button>
            ))}
          </div>
          {items.length === 0 && <p className="md-vacio">Este día todavía no tiene fotos.</p>}
          <Nota key={actual} dia={actual} texto={notas[actual] ?? ""} corcho={corcho} guardarNota={(t) => escribir(actual, t)} />
        </div>
      </div>
      {ficha}
    </div>
  );
}
