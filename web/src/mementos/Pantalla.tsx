// La pantalla Mementos: se elige qué y cuándo, y se encadenan las plantillas. La misma en la web y en la app (WebView).
import { Baul } from "./Baul";
import { createPortal } from "react-dom";
import { useEffect, useMemo, useRef, useState, type CSSProperties } from "react";
import { QUES, calcular, encadenar, nombrePeriodo, periodo, periodoPorDefecto, type Datos, type Periodo, type Plantilla, type Que, type Resumen, type Tipo } from "./calculo";
import { Hoja } from "./plantillas";
import { imagenPantalla } from "./compartir";
import { VideoPanel, type PuertoVideo } from "./VideoPanel";
import { Historia, type Mando } from "./Historia";
import { Portada } from "./Portada";
import { anecdotas } from "./wiki";
import { sirve2 } from "./plantillas2";
import { sirve3 } from "./plantillas3";
import { Diario, type PuertoDiario } from "./Diario";
import "@fontsource/fraunces/latin-600-italic.css";
import "@fontsource/caveat/latin-600.css";
import "@fontsource/caveat/latin-700.css";
import "./estilos.css";

/** El color de la pantalla según el icono elegido. El icono oscuro no tiene color: se usa uno de respaldo. */
export const acentoDeIcono = (icono: string) => ({ "1": "#1F5F5B", "2a": "#C9A46A", "2b": "#7A3E5C", "2c": "#4338CA" }[icono.toLowerCase()] ?? "#F0B33C");
const CLAROS = ["#F0B33C", "#C9A46A"];

const icono = (d: string) => <svg viewBox="0 0 24 24" aria-hidden="true" fill="currentColor"><path d={d} /></svg>;
const FOTO = icono("M9 3 7.2 5H4a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-3.2L15 3Zm3 15a5 5 0 1 1 0-10 5 5 0 0 1 0 10Zm0-2a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z");
const CERRAR = icono("M19 6.4 17.6 5 12 10.6 6.4 5 5 6.4l5.6 5.6L5 17.6 6.4 19l5.6-5.6 5.6 5.6 1.4-1.4-5.6-5.6Z");
const OTRA = icono("M17.65 6.35A8 8 0 1 0 19.73 14h-2.08A6 6 0 1 1 12 6c1.66 0 3.14.69 4.22 1.78L13 11h7V4Z");
const DE_QUE: Record<Que, ReturnType<typeof icono>> = {
  series: icono("M21 3H3a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h5v2h8v-2h5a2 2 0 0 0 2-2V5a2 2 0 0 0-2-2Zm0 14H3V5h18Z"),
  pelis: icono("M18 4l2 4h-3l-2-4h-2l2 4h-3l-2-4H8l2 4H7L5 4H4a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V4Z"),
  podcasts: icono("M12 14a3 3 0 0 0 3-3V5a3 3 0 0 0-6 0v6a3 3 0 0 0 3 3Zm5.3-3c0 3-2.54 5.1-5.3 5.1S6.7 14 6.7 11H5a7 7 0 0 0 6 6.72V21h2v-3.28A7 7 0 0 0 19 11Z"),
  musica: icono("M12 3v10.55A4 4 0 1 0 14 17V7h4V3Z"),
  libros: icono("M18 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2ZM6 4h5v8l-2.5-1.5L6 12Z"),
};
const CINE = icono("M4 6a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2v-2.5l5 4v-11l-5 4V8a2 2 0 0 0-2-2Z");

/** De dónde salen los datos: la web pregunta al servidor; la app, a sí misma. */
export type Fuente = (desde: number, hasta: number) => Promise<Datos>;

type Pestana = "agenda" | "album" | "resumen";
const PESTANAS: [Pestana, string][] = [["agenda", "Agenda"], ["album", "Álbum"], ["resumen", "Resumen"]];
const leer = <T,>(k: string, d: T): T => { try { return JSON.parse(localStorage.getItem(k) ?? "") as T; } catch { return d; } };
const guardar = (k: string, v: unknown) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* sin almacenamiento */ } };
const isoDia = (ms: number) => { const f = new Date(ms); return `${f.getFullYear()}-${String(f.getMonth() + 1).padStart(2, "0")}-${String(f.getDate()).padStart(2, "0")}`; };
const msDia = (s: string) => { const [a, m, d] = s.split("-").map(Number); return new Date(a, m - 1, d).getTime(); };

export function PantallaMementos({ fuente, acento, compartir, nombre = "", traer, video, alVer, diario }: {
  diario: PuertoDiario; fuente: Fuente; acento: string; compartir: (png: string) => void; nombre?: string; traer?: (url: string) => Promise<string | false>; video: PuertoVideo;
  /** La app esconde sus menús mientras se ven los mementos. */
  alVer?: (abierto: boolean) => void;
}) {
  const [conVideo, setConVideo] = useState(false);
  const [pestana, setPestana] = useState<Pestana>(() => leer<Pestana>("mementos-pestana", "agenda"));
  const [huecoBoton, setHuecoBoton] = useState<HTMLElement | null>(null);
  const irAPestana = (p: Pestana) => { setPestana(p); guardar("mementos-pestana", p); };
  const mando = useRef<Mando | null>(null);
  const quien = nombre ? nombre.charAt(0).toUpperCase() + nombre.slice(1) : "";
  const titulo = quien ? `Los Mementos de ${quien}` : "Mis Mementos";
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
  const abierto = ver !== null;
  useEffect(() => { alVer?.(abierto); }, [abierto]);
  // El «atrás» de Android: cierra el vídeo o los mementos
  useEffect(() => {
    const atras = () => { if (conVideo) setConVideo(false); else setVer(null); };
    addEventListener("mementos-atras", atras);
    return () => removeEventListener("mementos-atras", atras);
  }, [conVideo]);

  const p: Periodo = tipo === "medida"
    ? { tipo, desde: msDia(medida.desde || isoDia(Date.now())), hasta: msDia(medida.hasta || isoDia(Date.now())) + 86_400_000 }
    : periodo(tipo, salto);

  const montar = (r: Resumen, n: number) => {
    const hojas = encadenar(r, leer<string[]>("mementos-ultimas", []), Math.random, { ...sirve2, ...sirve3 });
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
    const pantalla = mando.current?.quieta();
    if (!pantalla || haciendo) return;
    setHaciendo(true);
    try { compartir(await imagenPantalla(pantalla, traer)); } catch { setError("No se ha podido crear la imagen."); } finally { setHaciendo(false); }
  };

  return (
    <div className="mementos" style={{ "--a": acento, "--tinta": CLAROS.includes(acento) ? "#1D1B16" : "#FFFFFF" } as CSSProperties}>
      {ver ? (
        <>
          <Historia key={ver.n} raiz={hojasRef} mando={mando} pausada={conVideo} salir={() => setVer(null)}
            paginas={[<Portada key="portada" r={ver.r} quien={quien} />, ...ver.hojas.map((h) => <Hoja key={h} cual={h} r={ver.r} />)]}
            botones={<>
              <div className="m-barra-arriba">
                <span className="m-mano m-marca">Mementos</span>
                <button type="button" className="m-chip m-redondo" onClick={() => setVer(null)} aria-label="Elegir" title="Elegir qué y cuándo">{CERRAR}</button>
                <button type="button" className="m-chip m-redondo" onClick={() => montar(ver.r, ver.n + 1)} aria-label="Otra versión" title="Otra versión">{OTRA}</button>
                <button type="button" className="m-chip m-redondo" disabled={haciendo} onClick={alCompartir} aria-label="Compartir esta pantalla como imagen" title="Compartir esta pantalla">{FOTO}</button>
                <button type="button" className="m-chip m-redondo" onClick={() => { mando.current?.quieta(); setConVideo(true); }} aria-label="Crear un vídeo" title="Crear un vídeo">{CINE}</button>
              </div>
              {haciendo && <p className="m-aviso" role="status">Preparando la imagen…</p>}
              {error && <p className="m-aviso">{error}</p>}
            </>} />
          {conVideo && <VideoPanel puerto={video} hojas={hojasRef} titulo={titulo} periodo={nombrePeriodo(ver.r.periodo)} acento={acento} tinta={CLAROS.includes(acento) ? "#1D1B16" : "#FFFFFF"}
            recuerdos={[...ver.r.pelisVistas, ...ver.r.topSeries, ...ver.r.librosLeidos, ...ver.r.topArtistas, ...ver.r.topPodcasts].flatMap((x) => (x.imagen ? [{ imagen: x.imagen, nombre: x.nombre }] : []))}
            escuchadas={ver.r.topCanciones} traer={traer} cerrar={() => setConVideo(false)} />}
        </>
      ) : (
        <>
          <div className="md-pestanas">
            <nav aria-label="Secciones de Mementos">
              {PESTANAS.map(([id, nombre]) => <button key={id} type="button" aria-pressed={pestana === id} onClick={() => irAPestana(id)}>{nombre}</button>)}
            </nav>
            <span ref={setHuecoBoton} style={{ display: "contents" }} />
          </div>
          {pestana !== "resumen" ? (
            <Diario fuente={fuente} puerto={diario} vista={pestana} verAlbum={() => irAPestana("album")} botonArriba={(b) => huecoBoton && createPortal(b, huecoBoton)} />
          ) : (
        <div className="m-elegir">
          <header className="m-titulo"><h1>{titulo}</h1></header>
          <div className="m-pregunta">¿qué quieres recordar?</div>
          <div className="m-casillas">
            {QUES.map((q) => <button key={q.id} type="button" aria-label={q.nombre} title={q.nombre} aria-pressed={quiero.includes(q.id)} className={quiero.includes(q.id) ? "is-on" : ""} onClick={() => setQuiero(quiero.includes(q.id) ? quiero.filter((x) => x !== q.id) : [...quiero, q.id])}>{DE_QUE[q.id]}</button>)}
          </div>
          <div className="m-pregunta" style={{ marginTop: 18 }}>¿de cuándo?</div>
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
          {cargando && <div className="m-espera" role="status"><Baul /><span className="m-mano">Revelando…</span></div>}
          {error && <p className="m-aviso">{error}</p>}
        </div>
          )}
        </>
      )}
    </div>
  );
}
