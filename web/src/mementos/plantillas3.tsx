// Las plantillas 41 a 50, pensadas ya como una pantalla de historia.
import { useState, type CSSProperties, type ReactNode } from "react";
import { cifras, fechaCorta, horas, nombrePeriodo, numero, type Resumen } from "./calculo";
import { Cabeza, Pol, t, type Cierre } from "./plantillas";

type P = Cierre;
const Hoja = ({ fondo, color, children, estilo }: { fondo: string; color: string; children: ReactNode; estilo?: CSSProperties }) =>
  <section className="m-hoja" style={{ background: fondo, color, paddingBottom: 20, ...estilo }}>{children}</section>;
const tinta = "#1D1B16", claro = "#F1F5F9";
const Nota = ({ children }: { children: ReactNode }) => <div className="m-nota">{children}</div>;
const dec = (v: number) => v.toFixed(1).replace(".", ",");

function Racha({ r }: P) {
  // El mes en el que acaba la racha más larga
  let mejor: string[] = [], ahora: string[] = [];
  for (const d of r.activos) {
    const ayer = ahora.length ? new Date(`${ahora[ahora.length - 1]}T12:00`).getTime() + 86_400_000 : 0;
    ahora = ayer && new Date(ayer).toDateString() === new Date(`${d}T12:00`).toDateString() ? [...ahora, d] : [d];
    if (ahora.length > mejor.length) mejor = ahora;
  }
  const fin = new Date(`${mejor[mejor.length - 1]}T12:00`), ini = new Date(`${mejor[0]}T12:00`);
  const a = fin.getFullYear(), m = fin.getMonth(), hueco = (new Date(a, m, 1).getDay() + 6) % 7;
  const dias = new Set(mejor);
  return (
    <Hoja fondo="#F4F6FB" color="#0F172A">
      <Cabeza sobre="sin fallar" titulo={`${r.racha} días seguidos`} />
      <div className="m-pol m-sube" style={{ margin: "16px 22px", width: "auto", borderTop: "14px solid var(--a)", padding: 14 }}>
        <div className="m-mano" style={{ fontSize: 30 }}>{fin.toLocaleDateString("es-ES", { month: "long" })}</div>
        <div className="m-mini-cal" style={{ fontSize: 15, fontWeight: 700, gap: 5 }}>
          {Array.from({ length: hueco }, (_, i) => <span key={`h${i}`} />)}
          {Array.from({ length: new Date(a, m + 1, 0).getDate() }, (_, i) => {
            const si = dias.has(`${a}-${String(m + 1).padStart(2, "0")}-${String(i + 1).padStart(2, "0")}`);
            return <span key={i} style={si ? { background: t(0, 0.72, 0.17) } : undefined}>{i + 1}</span>;
          })}
        </div>
      </div>
      <Nota>del {fechaCorta(ini.getTime())} al {fechaCorta(fin.getTime())}, ni un día en blanco 🔥</Nota>
    </Hoja>
  );
}
function Record_({ r }: P) {
  return (
    <Hoja fondo="#2a1f17" color={claro}>
      <Cabeza sobre="el día récord" titulo={fechaCorta(r.diaRecord!.at)} />
      <div style={{ padding: "14px 30px", rotate: "-1.5deg" }}>
        <div className="m-ticket" style={{ fontSize: 15, lineHeight: 2.3 }}>
          <div style={{ textAlign: "center", fontWeight: 700 }}>MEMENTOS · SESIÓN CONTINUA</div><hr />
          {r.record.map((x) => <div key={x.nombre} className="m-fila m-puesto" style={{ border: 0, padding: 0 }}><span style={{ fontSize: 15 }}>{x.nombre} · {x.detalle}</span><small style={{ whiteSpace: "nowrap" }}>{horas(x.min)}</small></div>)}
          <hr /><div className="m-fila" style={{ fontSize: 22 }}><b>TOTAL</b><b>{horas(r.diaRecord!.min)}</b></div>
          <div className="m-codigo" aria-hidden="true" />
        </div>
      </div>
      <div className="m-mano" style={{ textAlign: "center", fontSize: 26 }}>ese día no paraste</div>
    </Hoja>
  );
}
function Decadas({ r }: P) {
  const top = [...r.decadas].sort((a, b) => b.n - a.n)[0];
  const l = r.decadas.slice(-7), max = Math.max(...l.map((x) => x.n));
  return (
    <Hoja fondo="linear-gradient(180deg,#3b2c20,#1e160f)" color="#FFF3D6">
      <Cabeza sobre="máquina del tiempo" titulo={`Donde más viajas: ${top.decada}`} />
      <div style={{ padding: "18px 20px 0" }}>
        <div className="m-lomos" style={{ height: 210 }}>
          {l.map((x, i) => <div key={x.decada} className="m-lomo" style={{ height: 90 + (110 * x.n) / max, width: 44, background: t(i * 50, 0.6, 0.14), color: "#fff" }}>{x.decada} · {x.n}</div>)}
        </div>
        <div className="m-balda" />
      </div>
      {r.antiguo && <div style={{ padding: "26px 90px 0" }}><Pol de={r.antiguo} alto={150} titulo={`${r.antiguo.nombre}, ${r.antiguo.valor}`} sub="lo más antiguo" giro={-3} /></div>}
    </Hoja>
  );
}
function Caras({ r }: P) {
  const [a, ...resto] = r.actor;
  return (
    <Hoja fondo="linear-gradient(180deg,#3a0d14,#14060a)" color="#FFF3D6">
      <div className="m-bombillas" />
      <Cabeza sobre="caras conocidas" titulo={a.nombre} />
      <div style={{ padding: "10px 60px 0" }}><Pol de={a.titulos[0]} alto={230} titulo={`${a.titulos.length} títulos`} sub={a.titulos.slice(0, 3).map((x) => x.nombre).join(", ")} giro={-2} /></div>
      <div className="m-dos">{resto.map((x, i) => <Pol key={x.nombre} de={x.titulos[0]} alto={90} titulo={x.nombre} sub={`${x.titulos.length} títulos`} giro={i ? -4 : 4} />)}</div>
      <div className="m-bombillas" />
    </Hoja>
  );
}
function Generos({ r }: P) {
  const colores = [0, 60, 140, 220, 300];
  return (
    <Hoja fondo="#14100A" color={claro} estilo={{ paddingBottom: 0 }}>
      <Cabeza sobre="de qué vas" titulo={`${r.todosGeneros[0].nombre} es lo tuyo`} />
      <div style={{ marginTop: 10 }}>
        {r.todosGeneros.map((g, i) => (
          <div key={g.nombre} className="m-bloque" style={{ marginTop: 6, padding: `${[34, 24, 18, 12, 10][i]}px 22px`, background: t(colores[i], 0.8, 0.13), color: "#14100A" }}>
            <div className="m-fila m-base"><span style={{ fontSize: [56, 38, 30, 24, 20][i], fontWeight: 900, letterSpacing: "-.03em", lineHeight: 1 }}>{g.nombre}</span><b style={{ fontSize: 22, whiteSpace: "nowrap" }}>{g.pct} %</b></div>
          </div>
        ))}
      </div>
    </Hoja>
  );
}
function Critico({ r }: P) {
  const total = r.notas.reduce((a, b) => a + b, 0), max = Math.max(...r.notas);
  return (
    <Hoja fondo="repeating-linear-gradient(#FBF6E8 0 25px,#B9C9DA 25px 26px)" color="#1c2a52">
      <Cabeza sobre="el crítico" titulo={`${dec(r.notaMedia)} de nota media`} />
      <div style={{ padding: "12px 22px" }}>
        {r.notas.map((n, i) => ({ n, i })).filter((x) => x.n > 0).reverse().slice(0, 7).map((x, k) => (
          <div key={x.i} style={{ display: "flex", gap: 10, alignItems: "center", height: 46 }}>
            <b className="m-mano" style={{ fontSize: 28, width: 52 }}>{x.i}★</b>
            <span className="m-barra" style={{ flex: 1, background: "none", height: 20, margin: 0 }}><i style={{ width: `${Math.max(5, (100 * x.n) / max)}%`, background: t(k * 45, 0.68, 0.15), borderRadius: "2px 8px 6px 3px" }} /></span>
            <span className="m-mano" style={{ fontSize: 24, width: 34, textAlign: "right" }}>{x.n}</span>
          </div>
        ))}
      </div>
      <Nota>{total} {total === 1 ? "nota puesta" : "notas puestas"}{r.mejor ? `. La mejor: ${r.mejor.nombre}` : ""}</Nota>
    </Hoja>
  );
}
function Espera({ r }: P) {
  const e = r.espera!;
  const rato = (h: number) => (h >= 48 ? `${numero(h / 24)} días` : h >= 1.5 ? `${numero(h)} horas` : "un rato");
  return (
    <Hoja fondo="#F4EEDF" color={tinta} estilo={{ fontFamily: "Georgia,serif", padding: "22px 20px 26px" }}>
      <div style={{ textAlign: "center", fontSize: 32, fontWeight: 700, borderBottom: `4px double ${tinta}`, paddingBottom: 8 }}>El Memento</div>
      <h2 style={{ fontSize: 34, lineHeight: 1.08, margin: "18px 0 8px" }}>Tardas {rato(e.horas)} en oír lo nuevo</h2>
      <p style={{ margin: 0 }}>De media, desde que sale un episodio hasta que lo terminas. Contados {e.n} de hace menos de un mes.</p>
      {r.topPodcasts[0] && <div style={{ padding: "18px 50px 0" }}><Pol de={r.topPodcasts[0]} alto={170} titulo={r.topPodcasts[0].nombre} sub="el que más suena" giro={2} /></div>}
      {e.feed && <div className="m-pie" style={{ marginTop: 18, padding: 16, background: t(0, 0.85, 0.1) }}>Con «{e.feed}» no esperas: {rato(e.horasFeed)}.</div>}
    </Hoja>
  );
}
function Nuevas({ r }: P) {
  // Seis repartidos por todo el periodo
  const l = r.nuevos.length <= 6 ? r.nuevos : Array.from({ length: 6 }, (_, i) => r.nuevos[Math.round((i * (r.nuevos.length - 1)) / 5)]);
  return (
    <Hoja fondo={t(100, 0.82, 0.09)} color="#14100A">
      <Cabeza sobre="caras nuevas" titulo={`${r.nuevos.length} descubrimientos`} />
      <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "16px 14px", padding: "18px 20px 0" }}>
        {l.map((x, i) => <Pol key={x.nombre} de={x} alto={96} titulo={x.nombre} sub={fechaCorta(x.at)} giro={[-3, 3, -2, 2, -4, 3][i]} cinta />)}
      </div>
    </Hoja>
  );
}
function Comparar({ r }: P) {
  const dif = r.minutos - r.antesMin;
  return (
    <Hoja fondo="#07130d" color="#E9FFE9">
      <Cabeza sobre="antes y ahora" titulo={Math.abs(dif) >= 60 ? `${horas(Math.abs(dif))} ${dif > 0 ? "más" : "menos"}` : "Más o menos igual"} />
      <div className="m-mano" style={{ padding: "0 22px", fontSize: 22, opacity: 0.8 }}>{r.antesNombre} → {nombrePeriodo(r.periodo)}</div>
      {r.antes.slice(0, 4).map((x) => (
        <div key={x.nombre} style={{ padding: "12px 18px", borderBottom: "1px solid #fff2" }}>
          <div className="m-mano" style={{ fontSize: 24 }}>{x.nombre}</div>
          <div className="m-fila" style={{ alignItems: "center" }}>
            {([[x.antes, "#E9FFE9", 0.45], [x.ahora, x.ahora >= x.antes ? "#7CFF9B" : "#FF7C8C", 1]] as const).map(([n, color, o], k) => (
              <span key={k} style={{ display: "flex", gap: 3, opacity: o }}>{String(n).split("").map((d, j) => <span key={j} className="m-digito" style={{ color }}>{d}</span>)}</span>
            ))}
          </div>
        </div>
      ))}
    </Hoja>
  );
}
/** Dos verdades y una mentira, sacadas de las cifras del periodo. */
export function frases(r: Resumen): { texto: string; falsa: boolean; verdad: string }[] {
  const l = cifras(r).map((c) => {
    const n = Number(c.n.replace(/\./g, ""));
    return { n, texto: c.texto };
  }).filter((x) => x.n >= 3).slice(0, 3);
  const mentira = (r.periodo.desde / 86_400_000) % l.length | 0;
  return l.map((x, i) => {
    const falsa = i === mentira;
    return { falsa, texto: `han sido ${numero(falsa ? Math.round(x.n * 1.6) + 2 : x.n)} ${x.texto}`, verdad: `en realidad, ${numero(x.n)}` };
  });
}
function Mentira({ r }: P) {
  const l = frases(r);
  const [elegida, setElegida] = useState<number | null>(null);
  const mala = l.find((x) => x.falsa)!;
  return (
    <Hoja fondo="#2f3a44" color={claro}>
      <Cabeza sobre="toca la que no te creas" titulo="Una es mentira" />
      <div style={{ display: "flex", flexDirection: "column", gap: 18, padding: "20px 28px" }}>
        {l.map((x, i) => (
          <button key={i} type="button" className="m-sube m-mano" onClick={() => setElegida(i)} style={{ border: 0, minHeight: 100, padding: "14px 18px", fontSize: 28, lineHeight: 1.1, color: tinta, background: ["#FDE9A9", "#FFC4D6", "#C3EBFF"][i], rotate: `${[-2, 2, -1][i]}deg`, boxShadow: "0 10px 20px #0006", cursor: "pointer", filter: elegida !== null && !x.falsa ? "grayscale(1) brightness(.7)" : "none", scale: elegida !== null && x.falsa ? "1.07" : "1" }}>{x.texto}</button>
        ))}
      </div>
      <div className="m-mano" aria-live="polite" style={{ textAlign: "center", fontSize: 28, minHeight: 34 }}>{elegida !== null && `${l[elegida].falsa ? "¡pillada!" : "esa era verdad…"} ${mala.verdad}`}</div>
    </Hoja>
  );
}

function Paginas({ r }: P) {
  const { total, libros, gordo } = r.paginas;
  // Un taco de folios: cada raya, unas cuantas páginas
  const rayas = Math.max(6, Math.min(34, Math.round(total / 40)));
  return (
    <Hoja fondo="linear-gradient(180deg,#F6EEDC,#E8DCC0)" color={tinta}>
      <Cabeza sobre="página a página" titulo={`${numero(total)} páginas`} />
      <div style={{ padding: "14px 0 0", display: "flex", flexDirection: "column-reverse", alignItems: "center" }} aria-hidden="true">
        {Array.from({ length: rayas }, (_, i) => <div key={i} style={{ width: 190, height: 6, marginTop: 1, background: i % 5 === 4 ? t(i * 9, 0.62, 0.13) : "#fff", boxShadow: "0 1px 0 rgb(0 0 0 / .25)", transform: `translateX(${((i * 7) % 11) - 5}px)` }} />)}
      </div>
      {gordo && <div style={{ padding: "22px 90px 0" }}><Pol de={gordo} alto={170} titulo={gordo.nombre} sub={`el más gordo: ${numero(gordo.valor)} páginas`} giro={-3} /></div>}
      <Nota>{libros === 1 ? "en un solo libro" : `repartidas en ${libros} libros`} 📖</Nota>
    </Hoja>
  );
}
function Temas({ r }: P) {
  const [a] = r.temas, max = a.pct || 1;
  return (
    <Hoja fondo="linear-gradient(180deg,#10233a,#08121f)" color={claro}>
      <Cabeza sobre="de qué van tus podcasts" titulo={a.nombre} />
      <div style={{ padding: "18px 26px 0", display: "grid", gap: 16 }}>
        {r.temas.map((x, i) => (
          <div key={x.nombre}>
            <div className="m-fila" style={{ fontWeight: 700, fontSize: 16 }}><span>{x.nombre}</span><span>{x.pct} %</span></div>
            <div style={{ height: 14, borderRadius: 7, marginTop: 5, background: "rgb(255 255 255 / .14)" }}>
              <div style={{ height: "100%", borderRadius: 7, width: `${Math.max(4, (x.pct * 100) / max)}%`, background: t(i * 55, 0.72, 0.15) }} />
            </div>
          </div>
        ))}
      </div>
      <Nota>{horas(a.min)} de {a.nombre.toLowerCase()} 🎙️</Nota>
    </Hoja>
  );
}

export const PLANTILLAS3 = { racha: Racha, record: Record_, decadas: Decadas, caras: Caras, generos: Generos, critico: Critico, espera: Espera, nuevas: Nuevas, comparar: Comparar, mentira: Mentira, paginas: Paginas, temas: Temas };
export const sirve3: Partial<Record<string, (r: Resumen) => boolean>> = {
  racha: (r) => r.racha >= 3, record: (r) => !!r.diaRecord && r.record.length >= 1, decadas: (r) => r.decadas.length >= 2, caras: (r) => r.actor.length >= 1,
  generos: (r) => r.todosGeneros.length >= 2, critico: (r) => r.notas.reduce((a, b) => a + b, 0) >= 3, espera: (r) => !!r.espera, nuevas: (r) => r.nuevos.length >= 2,
  comparar: (r) => r.antes.length >= 1, paginas: (r) => r.paginas.total >= 50, temas: (r) => r.temas.length >= 2, mentira: (r) => frases(r).length >= 3,
};
