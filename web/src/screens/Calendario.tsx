// Calendario único de Mementos: lo visto y lo escuchado (series, películas, podcasts y música) y los próximos estrenos.
// Dos filtros de «qué» (Vistas / Próximos estrenos) y cuatro de «de qué» (Series, Películas, Podcasts, Música): se puede tener uno o varios pulsados.
// Colores: verde = terminada, rojo = dejada, azul = en curso, ámbar = próximo estreno. Series y películas se distinguen además por su icono.
import { useEffect, useMemo, useRef, useState } from "react";
import { api, type Escuchas, type Estreno, type ItemDiario, type TipoMedia } from "../api";
import { Modal } from "../ui";
import { Anadir } from "./Diario";
import { Back, Calendar as IcoCal, Eye, Film, Mic, Music, Plus, Rows, Today, Tv, Book } from "../icons";

type Clase = "tv" | "movie" | "book" | "podcast" | "musica";
type Color = "verde" | "rojo" | "azul" | "ambar" | "gris";
interface Entrada { dia: string; clase: Clase; color: Color; titulo: string; detalle: string; poster: string | null; item?: ItemDiario; estreno?: boolean }

const pad = (n: number) => String(n).padStart(2, "0");
const aDia = (ms: number) => { const d = new Date(ms); return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`; };
const fechaLarga = (dia: string) => new Date(`${dia}T12:00:00`).toLocaleDateString("es-ES", { weekday: "long", day: "numeric", month: "long", year: "numeric" });
const colorDe = (i: ItemDiario): Color => (i.estado === "visto" ? "verde" : i.estado === "dejada" ? "rojo" : "azul");
const ICONO: Record<Clase, React.ReactNode> = { tv: <Tv />, movie: <Film />, book: <Book />, podcast: <Mic />, musica: <Music /> };
const NOMBRE: Record<Clase, string> = { tv: "Series", movie: "Películas", book: "Libros", podcast: "Podcasts", musica: "Música" };

function entradas(items: ItemDiario[], estrenos: Estreno[], esc: Escuchas | null, portadas: Record<string, string> = {}): Entrada[] {
  const out: Entrada[] = [];
  for (const i of items) {
    const color = colorDe(i);
    if (i.tipo === "book") {
      if ((i.estado === "visto" || i.estado === "dejada") && i.visto_en > 0) out.push({ dia: aDia(i.visto_en), clase: "book", color, titulo: i.titulo, detalle: i.estado === "dejada" ? "Dejado" : "Leído", poster: i.poster, item: i });
      for (const ms of i.revistas ?? []) out.push({ dia: aDia(ms), clase: "book", color, titulo: i.titulo, detalle: "Releído", poster: i.poster, item: i });
      continue;
    }
    if (i.tipo === "movie") {
      // La película vista (y cada vez que la volviste a ver); una dejada también con su fecha
      if ((i.estado === "visto" || i.estado === "dejada") && i.visto_en > 0) out.push({ dia: aDia(i.visto_en), clase: "movie", color, titulo: i.titulo, detalle: i.estado === "dejada" ? "Dejada" : "Vista", poster: i.poster, item: i });
      for (const ms of i.revistas ?? []) out.push({ dia: aDia(ms), clase: "movie", color, titulo: i.titulo, detalle: "Vista otra vez", poster: i.poster, item: i });
      continue;
    }
    const f = Object.entries(i.eps_fechas ?? {});
    for (const [k, ms] of f) { const [t, e] = k.split("x"); out.push({ dia: aDia(ms), clase: "tv", color, titulo: i.titulo, detalle: `T${t}·E${e}`, poster: i.poster, item: i }); }
    // Sin fechas por capítulo (p. ej. venida de Trakt solo con la última fecha): también se marca, sea cual sea su estado
    if (f.length === 0 && i.visto_en > 0 && (i.estado === "visto" || i.estado === "dejada" || i.estado === "viendo")) out.push({ dia: aDia(i.visto_en), clase: "tv", color, titulo: i.titulo, detalle: i.estado === "visto" ? "Serie entera" : i.estado === "dejada" ? "Dejada tras ver esto" : "Visto", poster: i.poster, item: i });
    for (const ms of i.revistas ?? []) out.push({ dia: aDia(ms), clase: "tv", color, titulo: i.titulo, detalle: "Vista otra vez", poster: i.poster, item: i });
  }
  for (const e of estrenos) out.push({ dia: e.fecha ? e.fecha.slice(0, 10) : "", clase: e.tipo, color: "ambar", titulo: e.titulo, detalle: e.origen === "serie" ? `Estreno ${e.detalle}` : e.tipo === "movie" ? "Estreno" : e.detalle === "Estreno" ? "Estreno de la serie" : `Estreno ${e.detalle}`, poster: e.poster, estreno: true, item: items.find((x) => x.id === e.id) });
  if (esc) {
    for (const p of esc.podcasts) out.push({ dia: aDia(p.at), clase: "podcast", color: "gris", titulo: p.titulo, detalle: p.podcast, poster: p.imagen });
    const porDia = new Map<string, { n: number; m: Escuchas["musica"][number] }>();
    for (const m of esc.musica) { const k = `${aDia(m.at)}|${m.id}`; const a = porDia.get(k); if (a) a.n++; else porDia.set(k, { n: 1, m }); }
    for (const [k, { n, m }] of porDia) out.push({ dia: k.split("|")[0], clase: "musica", color: "gris", titulo: m.titulo, detalle: `${m.artista}${n > 1 ? ` · ×${n}` : ""}`, poster: portadas[m.id] ?? null });
  }
  return out;
}

export function Calendario({ tipoInicial, onClose, onAbrir }: { tipoInicial: Clase; onClose: () => void; onAbrir: (i: ItemDiario) => void }) {
  const [items, setItems] = useState<ItemDiario[] | null>(null);
  const [estrenos, setEstrenos] = useState<Estreno[]>([]);
  const [esc, setEsc] = useState<Escuchas | null>(null);
  const toqueX = useRef(0);
  const vistas = true; // siempre sale todo: los colores distinguen lo visto, lo dejado, lo que está en curso y los estrenos
  const proximos = true;
  const [clases, setClases] = useState<Set<Clase>>(new Set([tipoInicial]));
  const [agenda, setAgenda] = useState(() => localStorage.getItem("mementos-cal-agenda") === "1");
  const [seguir, setSeguir] = useState<"elegir" | TipoMedia | null>(null);
  const hoyRef = useRef<HTMLHeadingElement>(null);
  const ponerAgenda = (v: boolean) => { localStorage.setItem("mementos-cal-agenda", v ? "1" : "0"); setAgenda(v); };
  useEffect(() => {
    api.diarioTodo().then(setItems, () => setItems([]));
    api.estrenos().then(setEstrenos, () => {});
    api.escuchas().then(setEsc, () => {});
  }, []);

  const [mes, setMes] = useState(() => { const d = new Date(); return new Date(d.getFullYear(), d.getMonth(), 1); });
  // Las carátulas de las canciones, del mes que se está viendo
  const [portadas, setPortadas] = useState<Record<string, string>>({});
  useEffect(() => {
    api.caratulasEscuchas(mes.getTime(), new Date(mes.getFullYear(), mes.getMonth() + 1, 1).getTime()).then((p) => setPortadas((v) => ({ ...v, ...p })), () => {});
  }, [mes]);
  const todas = useMemo(() => (items ? entradas(items, estrenos, esc, portadas) : []), [items, estrenos, esc, portadas]);
  const visibles = useMemo(() => todas.filter((e) => clases.has(e.clase) && (e.estreno ? proximos : vistas)), [todas, clases, vistas, proximos]);
  const sinFecha = useMemo(() => visibles.filter((e) => e.dia === ""), [visibles]);
  const porDia = useMemo(() => { const m = new Map<string, Entrada[]>(); for (const e of visibles) if (e.dia) (m.get(e.dia) ?? m.set(e.dia, []).get(e.dia)!).push(e); return m; }, [visibles]);

  const hoy = aDia(Date.now());
  const [dia, setDia] = useState(hoy);
  const mover = (n: number) => setMes((m) => new Date(m.getFullYear(), m.getMonth() + n, 1));
  const primero = (mes.getDay() + 6) % 7; // la semana empieza en lunes
  const total = new Date(mes.getFullYear(), mes.getMonth() + 1, 0).getDate();
  const celdas = [...Array(primero).fill(null), ...Array.from({ length: total }, (_, i) => i + 1)];
  const clave = (d: number) => `${mes.getFullYear()}-${pad(mes.getMonth() + 1)}-${pad(d)}`;
  const delMes = [...porDia].filter(([k]) => k.startsWith(`${mes.getFullYear()}-${pad(mes.getMonth() + 1)}`)).reduce((a, [, v]) => a + v.length, 0);
  const seleccion = porDia.get(dia) ?? [];
  const diasAgenda = useMemo(() => [...new Set([...porDia.keys(), hoy])].sort(), [porDia, hoy]);
  useEffect(() => { if (agenda && items) hoyRef.current?.scrollIntoView({ block: "start" }); }, [agenda, items, diasAgenda.length]);
  const alternar = (c: Clase) => setClases((s) => { const n = new Set(s); if (n.has(c)) { if (n.size > 1) n.delete(c); } else n.add(c); return n; });
  const irAHoy = () => { const d = new Date(); setMes(new Date(d.getFullYear(), d.getMonth(), 1)); setDia(hoy); };
  const CORTO: Record<string, string> = { tv: "Series", movie: "Pelis", book: "Libros", podcast: "Podcasts", musica: "Música" };

  return (
    <Modal title="Calendario" icono={<IcoCal />} onClose={onClose} className="diario-modal calendario" cabecera={
      <div className="cal-pildora glass" role="group" aria-label="Acciones">
        <button className="cal-tog" onClick={() => setSeguir("elegir")} title="Seguir un estreno: buscar en TMDB y apuntarlo" aria-label="Seguir un estreno"><Plus /></button>
        <button className={`cal-tog${!agenda ? " on" : ""}`} aria-pressed={!agenda} onClick={() => ponerAgenda(false)} title="Vista de mes" aria-label="Vista de mes"><IcoCal /></button>
        <button className={`cal-tog${agenda ? " on" : ""}`} aria-pressed={agenda} onClick={() => ponerAgenda(true)} title="Vista de agenda" aria-label="Vista de agenda"><Rows /></button>
        <button className="cal-tog" onClick={irAHoy} title="Ir a hoy" aria-label="Ir a hoy"><Today /></button>
      </div>
    }>
      <div className="cal-filtros una-linea" role="group" aria-label="De qué">
        {(["tv", "movie", "book", "podcast", "musica"] as Clase[]).map((c) => (
          <button key={c} className={`cal-filtro glass${clases.has(c) ? " on" : ""}`} aria-pressed={clases.has(c)} onClick={() => alternar(c)}>{CORTO[c]}</button>
        ))}
      </div>
      {agenda ? (
        <div className="cal-agenda">
          {items === null ? <p className="muted">Cargando…</p> : diasAgenda.map((d) => {
            const es = porDia.get(d) ?? [];
            return (
              <section key={d} className="cal-agenda-dia">
                <h3 ref={d === hoy ? hoyRef : undefined} className={`cal-dia-titulo${d === hoy ? " es-hoy" : ""}`}>{fechaLarga(d)}{d === hoy ? " · hoy" : ""}</h3>
                {es.length === 0 ? <p className="muted small">Nada hoy.</p> : (
                  <ul className="cal-items">{es.map((e, i) => (
                    <li key={i}><button className={`cal-item c-${e.color}`} onClick={() => e.item && onAbrir(e.item)} disabled={!e.item}>
                      <span className="cal-ico" aria-label={NOMBRE[e.clase]}>{ICONO[e.clase]}</span>{e.poster ? <img src={e.poster} alt="" className="cal-poster" /> : null}
                      <span className="cal-txt"><strong>{e.titulo}</strong><span className="muted small">{e.detalle}</span></span></button></li>
                  ))}</ul>
                )}
              </section>
            );
          })}
        {sinFecha.length > 0 && (
          <div className="cal-sinfecha">
            <h3 className="cal-dia-titulo">Sin fecha todavía</h3>
            <p className="muted small">Tienen próximo capítulo o estreno, pero TMDB aún no le ha puesto día.</p>
            <ul className="cal-items">{sinFecha.map((e, i) => (
              <li key={i}><button className={`cal-item c-${e.color}`} onClick={() => e.item && onAbrir(e.item)} disabled={!e.item}>
                <span className="cal-ico" aria-label={NOMBRE[e.clase]}>{ICONO[e.clase]}</span>{e.poster ? <img src={e.poster} alt="" className="cal-poster" /> : null}
                <span className="cal-txt"><strong>{e.titulo}</strong><span className="muted small">{e.detalle}</span></span></button></li>
            ))}</ul>
          </div>
        )}
        </div>
      ) : (
      <>
      <div className="cal-cuerpo" onTouchStart={(e) => { toqueX.current = e.touches[0].clientX; }} onTouchEnd={(e) => { const dx = e.changedTouches[0].clientX - toqueX.current; if (Math.abs(dx) > 70) mover(dx < 0 ? 1 : -1); }}>
        <div className="cal-mes">
          <div className="cal-cab">
            <button className="glass-btn glass" onClick={() => mover(-1)} aria-label="Mes anterior"><Back /></button>
            <strong className="cal-mes-nombre" role="button" tabIndex={0} title="Ir a hoy" onClick={irAHoy} onKeyDown={(e) => { if (e.key === "Enter" || e.key === " ") irAHoy(); }}>{(t => t.charAt(0).toUpperCase() + t.slice(1))(mes.toLocaleDateString("es-ES", { month: "long", year: "numeric" }))}{items !== null && delMes > 0 ? ` (${delMes})` : ""}</strong>
            <button className="glass-btn glass" onClick={() => mover(1)} aria-label="Mes siguiente" style={{ transform: "scaleX(-1)" }}><Back /></button>
          </div>
          <div className="cal-rejilla" role="grid">
            {["L", "M", "X", "J", "V", "S", "D"].map((d) => <span key={d} className="cal-dow">{d}</span>)}
            {celdas.map((d, i) => {
              if (d === null) return <span key={`v${i}`} />;
              const k = clave(d); const es = porDia.get(k);
              const colores = es ? [...new Set(es.map((x) => x.color))].slice(0, 3) : [];
              return (
                <button key={d} className={`cal-dia${es ? " con" : ""}${k === dia ? " sel" : ""}${k === hoy ? " hoy" : ""}`} onClick={() => setDia(k)} aria-label={`${d}${es ? `, ${es.length} cosas` : ""}`}>
                  <span>{d}</span>
                  {es && <span className="cal-puntos">{[...new Map(es.map((x) => [x.clase, x])).values()].slice(0, 3).map((x) => <i key={x.clase} className={`cal-ti c-${x.color}`} aria-hidden="true">{ICONO[x.clase]}</i>)}</span>}
                </button>
              );
            })}
          </div>
        </div>
        <div className="cal-lista">
          <h3 className="cal-dia-titulo">{fechaLarga(dia)}</h3>
          {seleccion.length === 0 ? <p className="muted small">Nada ese día.</p> : (
            <ul className="cal-items">
              {seleccion.map((e, i) => (
                <li key={i}>
                  <button className={`cal-item c-${e.color}`} onClick={() => e.item && onAbrir(e.item)} disabled={!e.item}>
                    <span className="cal-ico" aria-label={NOMBRE[e.clase]}>{ICONO[e.clase]}</span>
                    {e.poster ? <img src={e.poster} alt="" className="cal-poster" /> : null}
                    <span className="cal-txt"><strong>{e.titulo}</strong><span className="muted small">{e.detalle}</span></span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
      {sinFecha.length > 0 && (
          <div className="cal-sinfecha">
            <h3 className="cal-dia-titulo">Sin fecha todavía</h3>
            <p className="muted small">Tienen próximo capítulo o estreno, pero TMDB aún no le ha puesto día.</p>
            <ul className="cal-items">{sinFecha.map((e, i) => (
              <li key={i}><button className={`cal-item c-${e.color}`} onClick={() => e.item && onAbrir(e.item)} disabled={!e.item}>
                <span className="cal-ico" aria-label={NOMBRE[e.clase]}>{ICONO[e.clase]}</span>{e.poster ? <img src={e.poster} alt="" className="cal-poster" /> : null}
                <span className="cal-txt"><strong>{e.titulo}</strong><span className="muted small">{e.detalle}</span></span></button></li>
            ))}</ul>
          </div>
        )}
      </>
      )}
      <div className="cal-leyenda" aria-label="Leyenda">
        <span className="ley"><span className="ley-ico"><Tv /></span>Serie</span>
        <span className="ley"><span className="ley-ico"><Film /></span>Película</span>
        <span className="ley"><span className="ley-ico"><Mic /></span>Podcast</span>
        <span className="ley"><span className="ley-ico"><Music /></span>Música</span>
        <span className="ley"><i className="cal-p c-verde" />Terminada</span>
        <span className="ley"><i className="cal-p c-azul" />En curso</span>
        <span className="ley"><i className="cal-p c-rojo" />Dejada</span>
        <span className="ley"><i className="cal-p c-ambar" />Próximo estreno</span>
      </div>
      {seguir === "elegir" && (
        <Modal title="Seguir un estreno" onClose={() => setSeguir(null)} actions={<button onClick={() => setSeguir(null)}>Cancelar</button>}>
          <p>Busca en TMDB una serie o película y se apunta como pendiente. Saldrá en «Próximos» cuando tenga fecha. (Los avisos de estreno solo existen en la app de Android.)</p>
          <div className="row-actions"><button className="glass-btn glass pill" onClick={() => setSeguir("tv")}><Tv /> Serie</button><button className="glass-btn glass pill" onClick={() => setSeguir("movie")}><Film /> Película</button></div>
        </Modal>
      )}
      {(seguir === "tv" || seguir === "movie") && <Anadir tipo={seguir} onClose={() => setSeguir(null)} onHecho={() => { setSeguir(null); api.estrenos().then(setEstrenos, () => {}); api.diarioTodo().then(setItems, () => {}); }} />}
    </Modal>
  );
}
