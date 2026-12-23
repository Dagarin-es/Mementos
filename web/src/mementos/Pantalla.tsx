// La pantalla Mementos: se elige qué y cuándo, y se encadenan las plantillas. La misma en la web y en la app (WebView).
import { useEffect, useMemo, useRef, useState, type CSSProperties } from "react";
import { QUES, calcular, cifras, encadenar, nombrePeriodo, periodo, periodoPorDefecto, type Datos, type Periodo, type Plantilla, type Que, type Resumen, type Tipo } from "./calculo";
import { Hoja } from "./plantillas";
import { imagenLarga } from "./compartir";
import { VideoPanel, type PuertoVideo } from "./VideoPanel";
import { animar } from "./animar";
import { anecdotas } from "./wiki";
import { sirve2 } from "./plantillas2";
import "@fontsource/caveat/latin-600.css";
import "@fontsource/caveat/latin-700.css";
import "./estilos.css";

/** El color de la pantalla según el icono elegido. El icono oscuro no tiene color: se usa uno de respaldo. */
export const acentoDeIcono = (icono: string) => ({ "1": "#1F5F5B", "2a": "#C9A46A", "2b": "#7A3E5C", "2c": "#4338CA" }[icono.toLowerCase()] ?? "#F0B33C");
const CLAROS = ["#F0B33C", "#C9A46A"];

const icono = (d: string) => <svg viewBox="0 0 24 24" aria-hidden="true" fill="currentColor"><path d={d} /></svg>;
const FOTO = icono("M9 3 7.2 5H4a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-3.2L15 3Zm3 15a5 5 0 1 1 0-10 5 5 0 0 1 0 10Zm0-2a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z");
const CINE = icono("M4 6a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2v-2.5l5 4v-11l-5 4V8a2 2 0 0 0-2-2Z");

/** De dónde salen los datos: la web pregunta al servidor; la app, a sí misma. */
export type Fuente = (desde: number, hasta: number) => Promise<Datos>;

const leer = <T,>(k: string, d: T): T => { try { return JSON.parse(localStorage.getItem(k) ?? "") as T; } catch { return d; } };
const guardar = (k: string, v: unknown) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* sin almacenamiento */ } };
const isoDia = (ms: number) => { const f = new Date(ms); return `${f.getFullYear()}-${String(f.getMonth() + 1).padStart(2, "0")}-${String(f.getDate()).padStart(2, "0")}`; };
const msDia = (s: string) => { const [a, m, d] = s.split("-").map(Number); return new Date(a, m - 1, d).getTime(); };

export function PantallaMementos({ fuente, acento, compartir, nombre = "", traer, video }: {
  fuente: Fuente; acento: string; compartir: (png: string) => void; nombre?: string; traer?: (url: string) => Promise<string | false>; video: PuertoVideo;
}) {
  const [conVideo, setConVideo] = useState(false);
  const quitarAnim = useRef<() => void>(() => {});
  const titulo = nombre ? `Los Mementos de ${nombre.charAt(0).toUpperCase()}${nombre.slice(1)}` : "Mis Mementos";
  const hojasRef = useRef<HTMLDivElement>(null);
  const [haciendo, setHaciendo] = useState(false);
  const def = useMemo(() => periodoPorDefecto(), []);
  const [quiero, setQuiero] = useState<Que[]>(() => leer("mementos-que", QUES.map((q) => q.id)));
  const [tipo, setTipo] = useState<Tipo>(def.tipo);
  const [salto, setSalto] = useState(def.tipo === "mes" ? 1 : 0);
  const [medida, setMedida] = useState({ desde: isoDia(Date.now() - 30 * 86_400_000), hasta: isoDia(Date.now()) });
  const [ver, setVer] = useState<{ r: Resumen; hojas: Plantilla[]; n: number } | null>(null);
  const [cargando, setCargando] = useState(false);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => guardar("mementos-que", quiero), [quiero]);
  useEffect(() => {
    if (!ver || !hojasRef.current) return;
    quitarAnim.current = animar(hojasRef.current);
    return () => quitarAnim.current();
  }, [ver]);

  const p: Periodo = tipo === "medida"
    ? { tipo, desde: msDia(medida.desde || isoDia(Date.now())), hasta: msDia(medida.hasta || isoDia(Date.now())) + 86_400_000 }
    : periodo(tipo, salto);

  const montar = (r: Resumen, n: number) => {
    const hojas = encadenar(r, leer<string[]>("mementos-ultimas", []), Math.random, sirve2);
    guardar("mementos-ultimas", hojas);
    setVer({ r, hojas, n });
  };
  const generar = async () => {
    setCargando(true); setError(null);
    try {
      const r = calcular(await fuente(p.desde, p.hasta), p, quiero);
      if (r.porQue.length === 0) setError(`No hay nada apuntado ${p.tipo === "anio" || p.tipo === "mes" ? `en ${nombrePeriodo(p)}` : "en esas fechas"} de lo que has marcado.`);
      else {
        // Anécdotas de la Wikipedia: si no hay red (o tarda), se sigue sin ellas
        const wiki = await Promise.race([anecdotas(r), new Promise<never[]>((ok) => setTimeout(() => ok([]), 9000))]).catch(() => []);
        const propias = r.curiosidades;
        r.curiosidades = Array.from({ length: Math.max(wiki.length, propias.length) }, (_, i) => [wiki[i], propias[i]]).flat().filter(Boolean);
        montar(r, (ver?.n ?? 0) + 1);
      }
    } catch (e) {
      setError((e as Error).message || "No se han podido leer los datos");
    } finally {
      setCargando(false);
    }
  };
  const alCompartir = async () => {
    if (!hojasRef.current || haciendo) return;
    quitarAnim.current();
    setHaciendo(true);
    try { compartir(await imagenLarga(hojasRef.current, traer)); } catch { setError("No se ha podido crear la imagen."); } finally { setHaciendo(false); }
  };

  return (
    <div className="mementos" style={{ "--a": acento, "--tinta": CLAROS.includes(acento) ? "#1D1B16" : "#FFFFFF" } as CSSProperties}>
      {ver ? (
        <>
          <div className="m-barra-arriba">
            <button type="button" className="m-chip" onClick={() => setVer(null)}>‹ Elegir</button>
            <button type="button" className="m-chip" onClick={() => montar(ver.r, ver.n + 1)}>Otra versión</button>
            <span className="m-hueco-flex" />
            <button type="button" className="m-chip m-redondo" disabled={haciendo} onClick={alCompartir} aria-label="Compartir como imagen" title="Compartir como imagen">{FOTO}</button>
            <button type="button" className="m-chip m-redondo" onClick={() => { quitarAnim.current(); setConVideo(true); }} aria-label="Crear un vídeo" title="Crear un vídeo">{CINE}</button>
          </div>
          {haciendo && <p className="m-aviso" role="status">Preparando la imagen…</p>}
          {error && <p className="m-aviso">{error}</p>}
          <div className="m-hojas" key={ver.n} ref={hojasRef}>
            <header className="m-titulo"><h1>{titulo}</h1><span className="m-mano">{nombrePeriodo(ver.r.periodo)}</span></header>
            {ver.hojas.map((h) => <Hoja key={h} cual={h} r={ver.r} />)}
          </div>
          {conVideo && <VideoPanel puerto={video} hojas={hojasRef} titulo={titulo} periodo={nombrePeriodo(ver.r.periodo)} acento={acento} tinta={CLAROS.includes(acento) ? "#1D1B16" : "#FFFFFF"}
            recuerdos={[...ver.r.pelisVistas, ...ver.r.topSeries, ...ver.r.librosLeidos, ...ver.r.topArtistas, ...ver.r.topPodcasts].flatMap((x) => (x.imagen ? [{ imagen: x.imagen, nombre: x.nombre }] : []))}
            escuchadas={ver.r.topCanciones} traer={traer} cerrar={() => setConVideo(false)} />}
          {ver.r.porQue.includes("podcasts") && ver.r.periodo.desde < msDia("2026-12-17") && <p className="m-aviso">Los podcasts solo cuentan desde el 17 de diciembre de 2026.</p>}
          <p className="m-aviso">{cifras(ver.r).length === 0 ? "" : "Las horas de series, pelis y música son aproximadas (duración de cada cosa)."}</p>
        </>
      ) : (
        <div className="m-elegir">
          <header className="m-titulo"><h1>{titulo}</h1></header>
          <div className="m-mano" style={{ fontSize: 24 }}>¿qué quieres recordar?</div>
          <div className="m-casillas">
            {QUES.map((q) => <label key={q.id} className={quiero.includes(q.id) ? "is-on" : ""}><input type="checkbox" checked={quiero.includes(q.id)} onChange={(e) => setQuiero(e.target.checked ? [...quiero, q.id] : quiero.filter((x) => x !== q.id))} />{q.nombre}</label>)}
          </div>
          <div className="m-mano" style={{ fontSize: 24, marginTop: 18 }}>¿de cuándo?</div>
          <div className="m-tipos">{([["semana", "Semana"], ["mes", "Mes"], ["anio", "Año"], ["medida", "A medida"]] as const).map(([id, n]) => <button key={id} type="button" className={tipo === id ? "is-on" : ""} aria-pressed={tipo === id} onClick={() => { setTipo(id); setSalto(id === "anio" ? 0 : id === "medida" ? 0 : 1); }}>{n}</button>)}</div>
          {tipo === "medida" ? (
            <div className="m-fechas">
              <label>Desde<input type="date" value={medida.desde} max={medida.hasta} onChange={(e) => setMedida({ ...medida, desde: e.target.value })} /></label>
              <label>Hasta<input type="date" value={medida.hasta} min={medida.desde} onChange={(e) => setMedida({ ...medida, hasta: e.target.value })} /></label>
            </div>
          ) : (
            <div className="m-salto">
              <button type="button" className="m-chip" aria-label="Anterior" onClick={() => setSalto(salto + 1)}>‹</button>
              <b>{nombrePeriodo(p)}</b>
              <button type="button" className="m-chip" aria-label="Siguiente" disabled={salto === 0} onClick={() => setSalto(salto - 1)}>›</button>
            </div>
          )}
          <button type="button" className="m-boton" disabled={cargando || quiero.length === 0} onClick={generar}>{cargando ? "Revelando…" : "Ver mis mementos"}</button>
          {error && <p className="m-aviso">{error}</p>}
        </div>
      )}
    </div>
  );
}
