// Las plantillas 1 a 18 (maquetas en diseno/mementos/); las otras, en plantillas2.tsx. Todas reciben el mismo resumen.
import { useState, type CSSProperties, type ReactNode } from "react";
import { PLANTILLAS2 } from "./plantillas2";
import { cifras, fechaCorta, horas, nombrePeriodo, numero, type Arte, type Curiosidad, type Plantilla, type Resumen, type Top } from "./calculo";

export const t = (h = 0, L = 0.78, C = 0.12) => `oklch(from var(--a) ${L} ${C} calc(h + ${h}))`;

const DIBUJOS: Record<Arte, ReactNode> = {
  planeta: <><circle cx="62" cy="40" r="22" fill="#fff" opacity=".85" /><ellipse cx="62" cy="40" rx="40" ry="8" fill="none" stroke="#fff" strokeWidth="2" opacity=".7" transform="rotate(-18 62 40)" /></>,
  campo: <><circle cx="74" cy="24" r="11" fill="#fff" opacity=".85" /><path d="M0 62Q30 48 60 60T100 56V100H0Z" fill="#000" opacity=".28" /></>,
  onda: <path d="M18 40v20M28 28v44M38 44v12M48 18v64M58 34v32M68 24v52M78 40v20M88 46v8M8 50v0" stroke="#fff" strokeWidth="5" strokeLinecap="round" opacity=".85" />,
  disco: <><circle cx="50" cy="50" r="34" fill="#000" opacity=".55" /><circle cx="50" cy="50" r="24" fill="none" stroke="#fff" opacity=".25" /><circle cx="50" cy="50" r="11" fill="#fff" opacity=".85" /><circle cx="50" cy="50" r="2.5" /></>,
  libro: <><path d="M18 28Q34 20 50 30Q66 20 82 28V74Q66 66 50 76Q34 66 18 74Z" fill="#fff" opacity=".85" /><path d="M50 30V76" stroke="#000" opacity=".3" strokeWidth="2" /></>,
  duna: <><circle cx="30" cy="30" r="14" fill="#fff" opacity=".8" /><path d="M0 74Q40 40 100 66V100H0Z" fill="#000" opacity=".25" /><path d="M0 92Q60 56 100 84V100H0Z" fill="#000" opacity=".35" /></>,
  silo: <><path d="M34 100V36a16 16 0 0 1 32 0v64Z" fill="#000" opacity=".4" /><path d="M38 50h24M38 64h24M38 78h24" stroke="#fff" strokeWidth="3" opacity=".7" /></>,
};

/** La «foto»: la carátula de verdad si la hay; debajo, un dibujo por si no carga. */
export function Foto({ arte, tono, imagen, alto }: { arte: Arte; tono: number; imagen?: string | null; alto: number }) {
  return (
    <div className="m-foto" style={{ height: alto, background: `linear-gradient(160deg,${t(tono, 0.8, 0.11)},${t(tono + 55, 0.38, 0.1)})` }}>
      <svg viewBox="0 0 100 100" aria-hidden="true">{DIBUJOS[arte]}</svg>
      {imagen && <img src={imagen} alt="" loading="lazy" onError={(e) => (e.currentTarget.style.display = "none")} />}
    </div>
  );
}
type Cosa = { arte: Arte; tono: number; imagen?: string | null };
export function Pol({ de, alto, titulo, sub, giro = 0, cinta, estilo }: { de: Cosa; alto: number; titulo?: ReactNode; sub?: ReactNode; giro?: number; cinta?: boolean; estilo?: CSSProperties }) {
  return (
    <div className="m-pol m-sube" style={{ rotate: `${giro}deg`, ...estilo }}>
      {cinta && <div className="m-cinta" />}
      <Foto arte={de.arte} tono={de.tono} imagen={de.imagen} alto={alto} />
      {titulo && <div className="m-pie">{titulo}</div>}
      {sub && <div className="m-sub">{sub}</div>}
    </div>
  );
}
export const Cabeza = ({ sobre, titulo }: { sobre: ReactNode; titulo: ReactNode }) => (
  <div className="m-cabeza"><div className="m-mano">{sobre}</div><h2>{titulo}</h2></div>
);

const nombreDe = (r: Resumen) => (r.periodo.tipo === "anio" ? `Tu ${nombrePeriodo(r.periodo)}` : r.periodo.tipo === "mes" ? `Tu ${nombrePeriodo(r.periodo).split(" ")[0]}` : "Tus días");
const min = (v: string) => v.charAt(0).toUpperCase() + v.slice(1);

/** Lo mejor de cada cosa, para portadas y cierres. */
export function destacados(r: Resumen): { x: Top; que: string }[] {
  const l: { x?: Top | null; que: string }[] = [
    { x: r.topArtistas[0], que: "lo que más sonó" }, { x: r.pelisVistas[0], que: "la peli" }, { x: r.topSeries[0], que: "la serie" },
    { x: r.topPodcasts[0], que: "el podcast" }, { x: r.librosLeidos[0], que: "el libro" },
  ];
  return l.filter((y): y is { x: Top; que: string } => !!y.x);
}
export function frasePantalla(r: Resumen) {
  const m = r.minSeries + r.minPelis;
  if (m >= 1440) return `Entre series y pelis has pasado ${numero(m / 1440)} ${m >= 2160 ? "días" : "día"} delante de la pantalla.`;
  if (r.minutos >= 120) return `En total, ${horas(r.minutos)} entre ver y escuchar.`;
  return `${r.dias} ${r.dias === 1 ? "día" : "días"} con algo que recordar.`;
}

// ---------- Portadas ----------
function Mesa({ r }: { r: Resumen }) {
  const d = destacados(r);
  return (
    <section className="m-hoja m-mesa">
      <Cabeza sobre={nombrePeriodo(r.periodo)} titulo={`${nombreDe(r)} sobre la mesa`} />
      {d[0] && <div style={{ padding: "8px 26px 0" }}><Pol de={d[0].x} alto={220} titulo={d[0].x.nombre} sub={`${min(d[0].que)} · ${d[0].x.detalle}`} giro={-2} cinta /></div>}
      <div className="m-dos">{d.slice(1, 3).map((y, i) => <Pol key={y.que} de={y.x} alto={120} titulo={y.x.nombre} sub={`${min(y.que)} · ${y.x.detalle}`} giro={i ? 5 : -6} estilo={{ marginTop: i ? 0 : 22 }} />)}</div>
      <div className="m-nota">{frasePantalla(r)}</div>
      <div className="m-dos">{d.slice(3, 5).map((y, i) => <Pol key={y.que} de={y.x} alto={110} titulo={y.x.nombre} sub={`${min(y.que)} · ${y.x.detalle}`} giro={i ? -7 : 4} estilo={{ marginTop: i ? 40 : 0 }} />)}</div>
    </section>
  );
}
function Revista({ r }: { r: Resumen }) {
  const d = destacados(r)[0]?.x;
  const portada = r.mejor ?? d;
  return (
    <section className="m-hoja" style={{ background: t(0, 0.8, 0.13), color: "#14100A", padding: "20px 20px 30px" }}>
      <div className="m-fila" style={{ fontSize: 12, fontWeight: 700, letterSpacing: ".08em" }}><span>{nombrePeriodo(r.periodo).toUpperCase()}</span><span>EDICIÓN ESPECIAL</span></div>
      <div style={{ fontSize: "clamp(48px,16vw,64px)", fontWeight: 900, letterSpacing: "-.07em", lineHeight: 1 }}>mementos</div>
      {portada && <div style={{ padding: "18px 8px 0" }}><Pol de={portada} alto={320} titulo={`En portada: ${portada.nombre}`} sub={portada.detalle} giro={-2} cinta /></div>}
      {r.diaRecord && <div className="m-exclusiva" style={{ background: t(180, 0.38, 0.11) }}>Exclusiva: {fechaCorta(r.diaRecord.at)}, {horas(r.diaRecord.min)} en un solo día</div>}
      <div style={{ marginTop: 26, borderTop: "3px solid #14100A" }}>
        {cifras(r).map((c) => <div key={c.que} className="m-sumario"><b>{c.n}</b><span>{c.texto}{c.detalle && ` · ${c.detalle}`}</span></div>)}
      </div>
    </section>
  );
}
function Fotomaton({ r }: { r: Resumen }) {
  return (
    <section className="m-hoja m-fotomaton">
      <Cabeza sobre="cuatro fotos" titulo={`Tu tira de ${r.periodo.tipo === "anio" || r.periodo.tipo === "mes" ? nombrePeriodo(r.periodo).split(" ")[0] : "estos días"}`} />
      <div className="m-tira m-sube">
        {destacados(r).slice(0, 4).map((y) => (
          <div key={y.que} style={{ marginBottom: 10 }}><Foto {...y.x} alto={150} /><div className="m-fila m-base"><span className="m-pie">{y.x.nombre}</span><span className="m-sub">{y.que}</span></div></div>
        ))}
        <div className="m-firma">MEMENTOS</div>
      </div>
    </section>
  );
}

// ---------- Cifras ----------
function Bloque({ tono, L, C, fg, children }: { tono: number; L: number; C: number; fg: string; children: ReactNode }) {
  return <div className="m-bloque m-sube" style={{ background: t(tono, L, C), color: fg }}>{children}</div>;
}
function Cifras({ r }: { r: Resumen }) {
  const estilos = [[0, 0.82, 0.13, "#14100A"], [70, 0.38, 0.11, "#fff"], [-60, 0.82, 0.11, "#14100A"], [160, 0.36, 0.09, "#fff"], [20, 0.86, 0.09, "#14100A"]] as const;
  return (
    <section className="m-hoja" style={{ background: "#0B1020", color: "#F1F5F9" }}>
      <Cabeza sobre={`${nombrePeriodo(r.periodo)} en números`} titulo="Lo que te llevaste" />
      {cifras(r).map((c, i) => {
        const [h, L, C, fg] = estilos[i % 5];
        const lista = c.que === "musica" ? r.topArtistas : c.que === "podcasts" ? r.topPodcasts : c.que === "series" ? r.topSeries : c.que === "pelis" ? r.pelisVistas : r.librosLeidos;
        return (
          <Bloque key={c.que} tono={h} L={L} C={C} fg={fg}>
            <div className="m-grande">{c.n}</div>
            <div className="m-texto">{c.texto}{c.detalle && <> · <b>{c.detalle}</b></>}</div>
            {lista.slice(0, 3).map((x, j) => <div key={x.nombre + j} className="m-puesto"><b>{j + 1}</b><span>{x.nombre}</span><small>{x.detalle}</small></div>)}
          </Bloque>
        );
      })}
      {r.generos.length > 0 && (
        <Bloque tono={-100} L={0.82} C={0.11} fg="#14100A">
          <div style={{ fontWeight: 700 }}>Tu género en series y pelis</div>
          <div className="m-grande" style={{ fontSize: 40 }}>{r.generos[0].nombre}</div>
          {r.generos.map((g) => <div key={g.nombre} style={{ marginTop: 12 }}><div className="m-fila" style={{ fontWeight: 700 }}><span>{g.nombre}</span><span>{g.pct} %</span></div><div className="m-barra"><i style={{ width: `${g.pct}%` }} /></div></div>)}
        </Bloque>
      )}
      {r.generoMusica && <Bloque tono={40} L={0.4} C={0.1} fg="#fff"><div style={{ fontWeight: 700 }}>En música, lo tuyo fue</div><div className="m-grande" style={{ fontSize: 44 }}>{r.generoMusica}</div></Bloque>}
    </section>
  );
}
function Mosaico({ r }: { r: Resumen }) {
  const meses = "Ene Feb Mar Abr May Jun Jul Ago Sep Oct Nov Dic".split(" ");
  const max = Math.max(...r.meses, 1), maxD = Math.max(...r.diaSemana, 1);
  return (
    <section className="m-hoja" style={{ background: "#F4F6FB", color: "#0F172A" }}>
      <Cabeza sobre="tu ritmo" titulo="Mes a mes" />
      <div className="m-rejilla">
        {meses.map((m, i) => {
          const L = 0.95 - (r.meses[i] / max) * 0.48;
          return <div key={m} className="m-mes m-sube" style={{ rotate: `${[-2, 1.5, -1, 2][i % 4]}deg` }}><div style={{ background: t(i * 9 - 40, L, 0.12), color: L < 0.62 ? "#fff" : "#14100A" }}>{r.meses[i] ? horas(r.meses[i]) : "–"}</div><span className="m-mano">{m}</span></div>;
        })}
      </div>
      <div style={{ padding: "30px 22px" }}>
        <div style={{ fontSize: 19, fontWeight: 900 }}>Tu día: el {["lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"][r.diaSemana.indexOf(maxD)]}</div>
        <div className="m-dias">{"LMXJVSD".split("").map((d, i) => <div key={d}><i style={{ height: 8 + (100 * r.diaSemana[i]) / maxD, background: t(i * 14, 0.6, 0.13) }} /><b>{d}</b></div>)}</div>
        {r.racha >= 3 && <p style={{ fontWeight: 700 }}>Tu mejor racha: {r.racha} días seguidos.</p>}
      </div>
    </section>
  );
}
function Estante({ titulo, sub, items, alto, ancho, altura }: { titulo: string; sub: string; items: Top[]; alto: number; ancho: (x: Top, i: number) => number; altura: (x: Top, i: number) => number }) {
  if (!items.length) return null;
  return (
    <div style={{ padding: "26px 18px 0" }}>
      <div style={{ fontSize: 20, fontWeight: 900 }}>{titulo}</div><div style={{ fontSize: 13, color: "#D9CBB5" }}>{sub}</div>
      <div className="m-lomos" style={{ height: alto + 10 }}>
        {items.map((x, i) => { const L = [0.82, 0.45, 0.68, 0.36, 0.75, 0.55][i % 6]; return <div key={x.nombre + i} className="m-lomo m-sube" style={{ width: ancho(x, i), height: altura(x, i), background: t(i * 47, L, 0.11), color: L > 0.6 ? "#14100A" : "#fff" }}>{x.nombre}</div>; })}
      </div>
      <div className="m-balda" />
    </div>
  );
}
function Estanteria({ r }: { r: Resumen }) {
  const rel = (l: Top[], x: Top) => x.valor / Math.max(...l.map((y) => y.valor), 1);
  const primero = r.librosLeidos[0] ?? r.topDiscos[0];
  return (
    <section className="m-hoja" style={{ background: "linear-gradient(180deg,#241a13,#14100d)", color: "#F8F1E4" }}>
      <Cabeza sobre="todo lo que te llevaste" titulo="Tu estantería" />
      <Estante titulo="Libros" sub={`${r.libros} ${r.libros === 1 ? "leído" : "leídos"}`} items={r.librosLeidos.slice(0, 9)} alto={170} ancho={(_, i) => [46, 30, 38, 26, 34][i % 5]} altura={(_, i) => [170, 150, 160, 140, 156][i % 5]} />
      <Estante titulo="Discos" sub="los que más sonaron · la altura son las veces" items={r.topDiscos.slice(0, 6)} alto={180} ancho={() => 46} altura={(x) => 80 + 100 * rel(r.topDiscos, x)} />
      <Estante titulo="Series" sub="el ancho son los capítulos" items={r.topSeries.slice(0, 5)} alto={170} ancho={(x) => 30 + 60 * rel(r.topSeries, x)} altura={(_, i) => [170, 150, 156, 138, 144][i % 5]} />
      {primero && <div style={{ padding: "34px 40px 46px" }}><Pol de={primero} alto={150} titulo={primero.nombre} sub={primero.detalle} giro={-3} cinta /></div>}
    </section>
  );
}
function Podio({ r }: { r: Resumen }) {
  return (
    <section className="m-hoja" style={{ background: "linear-gradient(180deg,#141a2b,#0a0d17)", color: "#F1F5F9", paddingBottom: 40 }}>
      <Cabeza sobre="los que más" titulo="Tu podio" />
      {([["Música", r.topArtistas], ["Podcasts", r.topPodcasts], ["Series", r.topSeries]] as const).filter(([, l]) => l.length >= 2).map(([tit, l]) => (
        <div key={tit} style={{ padding: "22px 16px 0" }}>
          <div style={{ fontSize: 19, fontWeight: 900, marginBottom: 12 }}>{tit}</div>
          <div className="m-podio">
            {[1, 0, 2].map((i) => {
              const x = l[i];
              if (!x) return <div key={i} />;
              return (
                <div key={i}>
                  <Pol de={x} alto={i === 0 ? 76 : 62} titulo={x.nombre} giro={[0, -3, 3][i]} />
                  <div className="m-peana" style={{ height: [96, 66, 46][i], background: `linear-gradient(180deg,${t(x.tono, i === 0 ? 0.6 : 0.46, 0.11)},${t(x.tono, 0.28, 0.07)})` }}><b>{x.unidad === "min" ? horas(x.valor) : numero(x.valor)}</b><small>{i + 1}º</small></div>
                </div>
              );
            })}
          </div>
        </div>
      ))}
    </section>
  );
}

// ---------- Fechas ----------
/** Como mucho `n` momentos, repartidos por todo el periodo. */
export const repartir = <T,>(l: T[], n: number): T[] => (l.length <= n ? l : Array.from({ length: n }, (_, i) => l[Math.round((i * (l.length - 1)) / (n - 1))]));
export const mesDe = (ms: number) => new Date(ms).toLocaleDateString("es-ES", { month: "long" }).toUpperCase();
function Cuerda({ r }: { r: Resumen }) {
  const l = repartir(r.eventos, 10);
  return (
    <section className="m-hoja" style={{ background: "#EFE6D4", color: "#2A2116" }}>
      <Cabeza sobre="lo que pasó, en orden" titulo="La cuerda" />
      <div className="m-cuerda">
        <svg viewBox="0 0 390 100" preserveAspectRatio="none" aria-hidden="true"><path d="M195 0C120 14 270 28 195 42S120 70 195 84S230 96 195 100" fill="none" stroke="#8B6F47" strokeWidth="2.5" vectorEffect="non-scaling-stroke" /></svg>
        {l.map((e, i) => (
          <div key={i} style={{ position: "relative" }}>
            {(i === 0 || mesDe(e.at) !== mesDe(l[i - 1].at)) && <div className="m-etq"><span style={{ background: t(e.tono, 0.4, 0.1) }}>{mesDe(e.at)}</span></div>}
            <div style={{ display: "flex", justifyContent: i % 2 ? "flex-end" : "flex-start", padding: "12px 22px" }}>
              <div style={{ width: "62%", position: "relative" }}><Pol de={e} alto={120} titulo={e.titulo} sub={`${fechaCorta(e.at)} · ${e.detalle}`} giro={i % 2 ? 4 : -4} /><div className="m-pinza" style={{ background: t(e.tono, 0.66, 0.13) }} /></div>
            </div>
          </div>
        ))}
      </div>
    </section>
  );
}
function Entradas({ r }: { r: Resumen }) {
  return (
    <section className="m-hoja" style={{ background: "#F4F6FB", color: "#0F172A", paddingBottom: 40 }}>
      <Cabeza sobre="tus sesiones" titulo="Entradas guardadas" />
      <div style={{ padding: "14px 18px", display: "flex", flexDirection: "column", gap: 16 }}>
        {repartir(r.eventos, 8).map((e, i) => (
          <div key={i} className="m-entrada m-sube" style={{ rotate: `${[-1.5, 1, -0.5, 1.5, -1][i % 5]}deg` }}>
            <div className="m-talon" style={{ background: t(e.tono, 0.42, 0.11) }}><b>{String(new Date(e.at).getDate()).padStart(2, "0")}</b><small>{mesDe(e.at).slice(0, 3)}</small></div>
            <div className="m-cuerpo"><div className="m-pie">{e.titulo}</div><div className="m-sub">{e.detalle}</div></div>
            <div style={{ width: 64, flex: "none" }}><Foto arte={e.arte} tono={e.tono} imagen={e.imagen} alto={96} /></div>
          </div>
        ))}
      </div>
    </section>
  );
}
function Cielo({ r }: { r: Resumen }) {
  const l = repartir(r.eventos, 8);
  const alto = 170 + l.length * 170;
  const pts = l.map((_, i) => [[90, 270, 120, 290, 100, 250, 130, 280][i], 190 + i * 165]);
  const estrellas = Array.from({ length: 140 }, (_, i) => [(i * 97) % 380 + 5, (i * 211) % (alto - 10) + 5, [1, 1, 1.5, 2][i % 4], [0.3, 0.5, 0.8][i % 3]]);
  return (
    <section className="m-hoja" style={{ background: "linear-gradient(180deg,#0B1020,color-mix(in oklab,var(--a) 22%,#0B1020) 60%,#05060c)", color: "#F1F5F9" }}>
      <div style={{ position: "relative", height: alto }}>
        <svg viewBox={`0 0 390 ${alto}`} preserveAspectRatio="none" aria-hidden="true" style={{ position: "absolute", inset: 0, width: "100%", height: "100%" }}>
          {estrellas.map(([x, y, rr, o], i) => <circle key={i} cx={x} cy={y} r={rr} fill="#fff" opacity={o} />)}
          <polyline points={pts.map((p) => p.join(",")).join(" ")} fill="none" stroke="var(--a)" strokeWidth="1.5" opacity=".7" />
        </svg>
        <div style={{ position: "relative" }}><Cabeza sobre="cada estrella, un recuerdo" titulo={`El cielo de ${nombrePeriodo(r.periodo).split(" ")[0]}`} /></div>
        {l.map((e, i) => <div key={i} style={{ position: "absolute", left: `calc(${(pts[i][0] / 390) * 100}% - 66px)`, top: pts[i][1] - 60, width: 132 }}><Pol de={e} alto={76} titulo={e.titulo} sub={fechaCorta(e.at)} giro={[-6, 5, -3, 6][i % 4]} /></div>)}
      </div>
      <div className="m-mano" style={{ textAlign: "center", fontSize: 28, padding: "10px 20px 30px" }}>{r.eventos.length} estrellas encendidas</div>
    </section>
  );
}
const LINEAS = { series: [-80, "Series"], podcasts: [60, "Podcasts"], pelis: [130, "Pelis"], libros: [20, "Libros"], musica: [0, "Música"] } as const;
function Metro({ r }: { r: Resumen }) {
  const l = repartir(r.eventos, 12);
  const color = (q: keyof typeof LINEAS) => t(LINEAS[q][0], 0.52, 0.14);
  return (
    <section className="m-hoja" style={{ background: "#F5F3EC", color: "#14181F", paddingBottom: 40 }}>
      <Cabeza sobre="línea a línea" titulo="El plano" />
      <div className="m-leyenda">{(Object.keys(LINEAS) as (keyof typeof LINEAS)[]).filter((q) => l.some((e) => e.que === q)).map((q) => <span key={q} style={{ background: color(q) }}>{LINEAS[q][1]}</span>)}</div>
      <div style={{ padding: "18px 22px 0" }}>
        {l.map((e, i) => (
          <div key={i} className="m-parada">
            {l[i + 1] && <i style={{ background: `linear-gradient(${color(e.que)},${color(l[i + 1].que)})` }} />}
            <b style={{ borderColor: color(e.que) }} />
            <div className="m-sube"><small>{fechaCorta(e.at).toUpperCase()}</small><div className="m-pie">{e.titulo}</div></div>
          </div>
        ))}
      </div>
    </section>
  );
}

// ---------- Curiosidades ----------
function Vuelta({ r }: { r: Resumen }) {
  const [i, setI] = useState(0);
  const [vuelta, setVuelta] = useState(false);
  const l = r.curiosidades.slice(0, 6);
  const c = l[i % l.length];
  return (
    <section className="m-hoja" style={{ background: "radial-gradient(90% 60% at 50% 40%,color-mix(in oklab,var(--a) 30%,#10131f),#07090f)", color: "#F1F5F9" }}>
      <Cabeza sobre="toca la foto" titulo="Dale la vuelta" />
      <div style={{ perspective: 1200, padding: "20px 34px 0" }}>
        <button type="button" className="m-carta" aria-label="Girar la foto" onClick={() => setVuelta(!vuelta)} style={{ transform: vuelta ? "rotateY(180deg)" : "none" }}>
          <div className="m-cara"><div className="m-pol" style={{ height: "100%" }}><Foto arte={c.arte} tono={c.tono} imagen={c.imagen} alto={360} /><div className="m-pie">{c.titulo}</div></div></div>
          <div className="m-cara m-dorso" style={{ borderBottomColor: t(c.tono, 0.6, 0.13) }}><div className="m-mano" style={{ fontSize: 38, lineHeight: 1 }}>{c.titulo}</div><p>{c.texto}</p><small>{c.fuente}</small></div>
        </button>
      </div>
      <div className="m-solo-captura" style={{ padding: "18px 30px 0", textAlign: "center" }}>{c.texto} <small>({c.fuente})</small></div>
      <div className="m-compartir" style={{ display: "flex", justifyContent: "center", padding: 30 }}><button type="button" className="m-boton m-hueco" style={{ width: "auto", padding: "0 28px" }} onClick={() => { setI((i + 1) % l.length); setVuelta(false); }}>Siguiente curiosidad · {(i % l.length) + 1} de {l.length}</button></div>
    </section>
  );
}
function Periodico({ r }: { r: Resumen }) {
  const [a, ...resto] = r.curiosidades;
  const p = r.pendientes.masViejo;
  return (
    <section className="m-hoja" style={{ background: "#EDE7DA", color: "#1D1B16", fontFamily: "Georgia,serif", padding: "22px 20px 40px" }}>
      <div style={{ textAlign: "center", borderBottom: "4px double #1D1B16", paddingBottom: 8 }}><div style={{ fontSize: 38, fontWeight: 700 }}>El Memento</div><div style={{ fontSize: 12 }}>Diario de lo que viste y escuchaste · {nombrePeriodo(r.periodo)}</div></div>
      <h2 style={{ fontSize: 28, lineHeight: 1.12, margin: "18px 0 10px" }}>{a.titulo}</h2>
      <Pol de={a} alto={170} giro={-1} />
      <p style={{ fontSize: 16, lineHeight: 1.55 }}>{a.texto} <small>({a.fuente})</small></p>
      <div className="m-columnas">{resto.slice(0, 4).map((c: Curiosidad, i) => <div key={i}><h3>{c.titulo}</h3><p>{c.texto}</p></div>)}</div>
      {p && <div className="m-pie m-sube" style={{ marginTop: 18, padding: 18, background: t(0, 0.85, 0.1) }}>Se busca: «{p.nombre}». Visto por última vez en tus pendientes, {p.detalle}.</div>}
    </section>
  );
}
function Adivina({ r }: { r: Resumen }) {
  const [cual, lista] = [["artista", r.topArtistas], ["podcast", r.topPodcasts], ["serie", r.topSeries]].find(([, l]) => (l as Top[]).length >= 3 && (l as Top[])[0].valor > (l as Top[])[1].valor) as [string, Top[]];
  const [elegida, setElegida] = useState<string | null>(null);
  const uno = lista[0];
  const opciones = lista.slice(0, 3).map((x) => x.nombre).sort((a, b) => a.localeCompare(b));
  return (
    <section className="m-hoja" style={{ background: "radial-gradient(100% 60% at 50% 20%,color-mix(in oklab,var(--a) 34%,#10131f),#090b13)", color: "#F1F5F9" }}>
      <Cabeza sobre="antes de enseñártelo…" titulo={`¿Adivinas tu ${cual} número uno?`} />
      <div style={{ padding: "16px 40px 0" }}>
        <div style={{ filter: elegida ? "none" : "blur(14px) grayscale(1)", transition: "filter 1s" }}><Pol de={uno} alto={230} titulo={elegida ? uno.nombre : "¿Quién será?"} sub={elegida ? uno.detalle : "elige abajo"} giro={-2} cinta /></div>
      </div>
      <div style={{ display: "flex", flexDirection: "column", gap: 10, padding: "26px 24px" }}>
        {opciones.map((n) => <button key={n} type="button" className={`m-boton m-hueco${elegida && n === uno.nombre ? " m-bien" : ""}`} onClick={() => setElegida(n)}>{n}</button>)}
        <div className="m-solo-captura m-mano" style={{ textAlign: "center", fontSize: 26 }}>Era {uno.nombre}.</div>
        <div aria-live="polite" className="m-mano" style={{ textAlign: "center", fontSize: 26, minHeight: 32 }}>{elegida && (elegida === uno.nombre ? "¡Te conoces bien!" : `Casi. Era ${uno.nombre}.`)}</div>
      </div>
    </section>
  );
}
function Fichero({ r }: { r: Resumen }) {
  return (
    <section className="m-hoja" style={{ background: "linear-gradient(180deg,color-mix(in oklab,var(--a) 22%,#2a1d12),#17100a)", color: "#F8F1E4", paddingBottom: 30 }}>
      <Cabeza sobre="cosas que quizá no sabías" titulo="Tu fichero" />
      <div style={{ height: 16 }} />
      {r.curiosidades.slice(0, 8).map((c, i) => (
        <div key={i} className="m-ficha m-sube" style={{ rotate: `${[-1.5, 1.2, -0.8, 1][i % 4]}deg`, borderTopColor: t(c.tono, 0.55, 0.13) }}>
          <div className="m-fila m-signatura"><span>FICHA {String(i + 1).padStart(3, "0")}</span><span>{c.fuente}</span></div>
          <div className="m-pie">{c.titulo}</div><div>{c.texto}</div>
        </div>
      ))}
    </section>
  );
}

// ---------- Cierres ----------
export const Compartir = ({ alCompartir }: { alCompartir: () => void }) => <button type="button" className="m-boton m-compartir" onClick={alCompartir}>Compartir como imagen</button>;
export const resumenLinea = (r: Resumen) => cifras(r).map((c) => `${c.n} ${c.texto}`).join(" · ");
export type Cierre = { r: Resumen; alCompartir: () => void };
function Cajon({ r, alCompartir }: Cierre) {
  const p = r.pendientes;
  const gris: CSSProperties = { filter: "saturate(.25) sepia(.35)" };
  const d = destacados(r);
  return (
    <section className="m-hoja" style={{ background: "linear-gradient(180deg,#2A211B,color-mix(in oklab,var(--a) 16%,#14100d))", color: "#F8F1E4", paddingBottom: 40 }}>
      <Cabeza sobre="sin prisas" titulo="El cajón de lo pendiente" />
      <div className="m-dos">
        {[[p.libros, p.libros === 1 ? "libro esperando" : "libros esperando", "libro"], [p.pelis, p.pelis === 1 ? "peli pendiente" : "pelis pendientes", "planeta"], [p.series, p.series === 1 ? "serie por empezar" : "series por empezar", "silo"]].filter(([n]) => n as number).slice(0, 2).map(([n, txt, arte], i) =>
          <Pol key={txt as string} de={{ arte: arte as Arte, tono: i * 90 }} alto={110} titulo={`${n} ${txt}`} giro={i ? 6 : -5} estilo={{ ...gris, marginTop: i ? 30 : 0 }} />)}
      </div>
      {p.masViejo && <div style={{ padding: "30px 40px 0" }}><Pol de={p.masViejo} alto={150} titulo={p.masViejo.nombre} sub={p.masViejo.detalle} giro={-3} estilo={gris} /></div>}
      {r.olvidado && <div style={{ padding: "30px 40px 0" }}><Pol de={r.olvidado} alto={170} titulo={`¿Y ${r.olvidado.nombre}?`} sub={r.olvidado.detalle} giro={2} cinta /></div>}
      {r.librosSinFecha > 0 && <div className="m-nota">Tienes {r.librosSinFecha} {r.librosSinFecha === 1 ? "libro leído sin fecha" : "libros leídos sin fecha"}. Pónsela en Libros y contarán aquí.</div>}
      <div style={{ padding: "34px 20px 0" }}>
        <div className="m-collage m-sube" style={{ background: `linear-gradient(150deg,${t(0, 0.82, 0.13)},${t(70, 0.68, 0.14)})` }}>
          <div style={{ fontSize: 24, fontWeight: 900 }}>Mis mementos · {nombrePeriodo(r.periodo)}</div>
          <div className="m-minis">{d.slice(0, 6).map((y, i) => <div key={y.que} style={{ rotate: `${[-4, 3, -2, 4, 2][i % 5]}deg` }}><Foto {...y.x} alto={58} /></div>)}</div>
          <div style={{ fontWeight: 700, lineHeight: 1.5 }}>{resumenLinea(r)}</div>
        </div>
        <Compartir alCompartir={alCompartir} />
      </div>
    </section>
  );
}
function Ticket({ r, alCompartir }: Cierre) {
  const d = destacados(r)[0]?.x;
  return (
    <section className="m-hoja" style={{ background: "linear-gradient(180deg,color-mix(in oklab,var(--a) 40%,#171210),#0d0b0a)", color: "#F8F1E4", padding: "26px 26px 30px" }}>
      <div className="m-ticket m-sube">
        <div style={{ textAlign: "center", fontSize: 26, fontWeight: 700 }}>MEMENTOS</div><div style={{ textAlign: "center" }}>Tu cuenta · {nombrePeriodo(r.periodo)}</div>
        <hr />
        {cifras(r).map((c) => <div key={c.que} className="m-fila"><span>{c.n} × {c.texto}</span><b>{c.detalle || "sin precio"}</b></div>)}
        <hr />
        <div className="m-fila"><span>TOTAL</span><b>{horas(r.minutos)}</b></div>
        {r.notaMedia > 0 && <div className="m-fila"><span>Propina: tu nota media</span><b>{r.notaMedia.toFixed(1).replace(".", ",")}</b></div>}
        <hr />
        {d && <div style={{ width: 150, margin: "0 auto" }}><Pol de={d} alto={100} titulo="gracias por volver" giro={-3} /></div>}
        <div className="m-codigo" aria-hidden="true" />
      </div>
      <Compartir alCompartir={alCompartir} />
    </section>
  );
}
function Casete({ r, alCompartir }: Cierre) {
  const d = destacados(r);
  const cara = (letra: string, l: { x: Top }[]) => l.length > 0 && (
    <div className="m-cinta-cara m-sube"><div style={{ fontSize: 13, fontWeight: 900, letterSpacing: ".14em" }}>CARA {letra}</div>
      {l.map(({ x }, i) => <div key={x.nombre} className="m-fila m-pie"><span>{i + 1}. {x.nombre}</span><span>{x.unidad === "min" ? horas(x.valor) : x.unidad === "★" ? (x.valor ? `${x.valor} ★` : "") : numero(x.valor)}</span></div>)}
    </div>
  );
  return (
    <section className="m-hoja" style={{ background: "linear-gradient(180deg,#15121f,#0b0a12)", color: "#F1F5F9" }}>
      <Cabeza sobre="para rebobinar" titulo={`Tu cinta de ${r.periodo.tipo === "anio" || r.periodo.tipo === "mes" ? nombrePeriodo(r.periodo).split(" ")[0] : "estos días"}`} />
      <div style={{ padding: "20px 22px 40px" }}>
        <div className="m-casete m-sube" style={{ background: t(0, 0.62, 0.13) }}>
          <div className="m-etiqueta">Lo mejor<small>{nombrePeriodo(r.periodo)}</small></div>
          <div className="m-ventana"><span /><i /><span /></div>
        </div>
        {cara("A", d.slice(0, 3))}{cara("B", d.slice(3, 5))}
        <Compartir alCompartir={alCompartir} />
      </div>
    </section>
  );
}

const PLANTILLAS: Record<Plantilla, (p: Cierre) => ReactNode> = {
  ...PLANTILLAS2,
  mesa: Mesa, revista: Revista, fotomaton: Fotomaton, cifras: Cifras, mosaico: Mosaico, estanteria: Estanteria, podio: Podio,
  cuerda: Cuerda, entradas: Entradas, cielo: Cielo, metro: Metro, vuelta: Vuelta, periodico: Periodico, adivina: Adivina, fichero: Fichero,
  cajon: Cajon, ticket: Ticket, casete: Casete,
};
export function Hoja({ cual, ...p }: Cierre & { cual: Plantilla }) {
  const C = PLANTILLAS[cual] as React.FC<Cierre>;
  return <C {...p} />;
}
