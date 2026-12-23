// Las otras 22 plantillas (de la 19 a la 40). Mismos datos que las primeras.
import type { CSSProperties, ReactNode } from "react";
import { cifras, fechaCorta, horas, nombrePeriodo, numero, type Evento, type Resumen, type Top } from "./calculo";
import { Cabeza, Compartir, Foto, Pol, destacados, frasePantalla, mesDe, repartir, resumenLinea, t, type Cierre } from "./plantillas";

type P = { r: Resumen };
const Hoja = ({ fondo, color, children, estilo }: { fondo: string; color: string; children: ReactNode; estilo?: CSSProperties }) =>
  <section className="m-hoja" style={{ background: fondo, color, paddingBottom: 30, ...estilo }}>{children}</section>;
const noche = "linear-gradient(180deg,#161b2e,#090b13)", papel = "#F4EEDF", tinta = "#1D1B16", claro = "#F1F5F9";
const cada = <T,>(l: T[], i: number) => l[i % l.length];
/** Todo lo destacado de cada lista, sin repetir, para álbumes y collages. */
const variados = (r: Resumen): Top[] => [r.pelisVistas, r.topSeries, r.topArtistas, r.topPodcasts, r.librosLeidos, r.topDiscos]
  .flatMap((l) => l.slice(0, 3)).filter((x, i, a) => a.findIndex((y) => y.nombre === x.nombre) === i);
const valorDe = (x: Top) => (x.unidad === "min" ? horas(x.valor) : x.unidad === "★" ? (x.valor ? `${x.valor} ★` : "") : `${numero(x.valor)} ${x.unidad}`);

// ---------- Portadas ----------
function Cartel({ r }: P) {
  const d = variados(r).slice(0, 7);
  return (
    <Hoja fondo={`linear-gradient(170deg,${t(-30, 0.55, 0.17)},${t(60, 0.3, 0.12)})`} color="#FFF8EC" estilo={{ textAlign: "center", padding: "30px 18px" }}>
      <div style={{ fontWeight: 700, letterSpacing: ".3em", fontSize: 12 }}>FESTIVAL</div>
      <div style={{ fontSize: 46, fontWeight: 900, lineHeight: 1, textTransform: "uppercase" }}>{nombrePeriodo(r.periodo)}</div>
      {d.map((x, i) => <div key={x.nombre} style={{ fontSize: [38, 30, 26, 22, 19, 17, 15][i], fontWeight: 900, marginTop: 10, lineHeight: 1.1, textTransform: "uppercase", opacity: 1 - i * 0.05 }}>{x.nombre}</div>)}
      <div className="m-mano" style={{ fontSize: 26, marginTop: 22 }}>{horas(r.minutos)} de actuaciones</div>
    </Hoja>
  );
}
function Postal({ r }: P) {
  const d = variados(r).slice(0, 4);
  return (
    <Hoja fondo={t(30, 0.45, 0.09)} color={tinta} estilo={{ padding: "34px 18px" }}>
      <div className="m-sube" style={{ background: "#FBF8F1", padding: 12, rotate: "-2deg", boxShadow: "0 18px 34px #0008" }}>
        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 6 }}>{d.map((x) => <Foto key={x.nombre} {...x} alto={120} />)}</div>
        <div className="m-mano" style={{ fontSize: 34, textAlign: "center", marginTop: 8 }}>Recuerdos desde {nombrePeriodo(r.periodo).split(" ")[0]}</div>
      </div>
      <div className="m-sube" style={{ background: papel, padding: 18, marginTop: 22, rotate: "1.5deg", display: "flex", gap: 14 }}>
        <div className="m-mano" style={{ fontSize: 23, lineHeight: 1.2, flex: 1 }}>{frasePantalla(r)} Ojalá estuvieras aquí.</div>
        <div style={{ width: 58, height: 70, border: `3px dashed ${tinta}55`, background: t(0, 0.75, 0.14), display: "grid", placeItems: "center", fontWeight: 900, fontSize: 24 }}>{r.dias}</div>
      </div>
    </Hoja>
  );
}
function Corcho({ r }: P) {
  const d = variados(r).slice(0, 6);
  return (
    <Hoja fondo="radial-gradient(circle at 20% 30%,#c29a6b,#8d6a43)" color={tinta}>
      <Cabeza sobre={nombrePeriodo(r.periodo)} titulo="Tu corcho" />
      <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 16, padding: "18px 18px 8px" }}>
        {d.map((x, i) => <div key={x.nombre} style={{ position: "relative", marginTop: i % 2 ? 24 : 0 }}><Pol de={x} alto={110} titulo={x.nombre} sub={x.detalle} giro={cada([-5, 4, 3, -4, -2, 5], i)} /><i className="m-chincheta" style={{ background: t(i * 60, 0.6, 0.18) }} /></div>)}
      </div>
    </Hoja>
  );
}
function Marquesina({ r }: P) {
  return (
    <Hoja fondo="linear-gradient(180deg,#3a0d14,#14060a)" color="#FFF3D6" estilo={{ padding: "26px 16px 30px" }}>
      <div className="m-bombillas" />
      <div style={{ background: "#FBF6E6", color: tinta, padding: "18px 14px", textAlign: "center" }}>
        <div style={{ fontSize: 12, fontWeight: 700, letterSpacing: ".3em" }}>HOY EN CARTEL</div>
        {destacados(r).map((y) => <div key={y.que} style={{ borderTop: "2px solid #1D1B1622", padding: "10px 0" }}><div style={{ fontSize: 22, fontWeight: 900, textTransform: "uppercase" }}>{y.x.nombre}</div><div style={{ fontSize: 12 }}>{y.que}</div></div>)}
      </div>
      <div className="m-bombillas" />
      <div className="m-mano" style={{ textAlign: "center", fontSize: 26 }}>sesión continua: {nombrePeriodo(r.periodo)}</div>
    </Hoja>
  );
}

// ---------- Cifras ----------
function Marcador({ r }: P) {
  return (
    <Hoja fondo="#07130d" color="#E9FFE9">
      <Cabeza sobre={nombrePeriodo(r.periodo)} titulo="El marcador" />
      {cifras(r).map((c, i) => (
        <div key={c.que} className="m-sube" style={{ display: "flex", alignItems: "center", gap: 14, padding: "12px 18px" }}>
          <div style={{ display: "flex", gap: 3 }}>{c.n.split("").map((d, k) => <span key={k} className="m-digito" style={{ color: t(i * 55, 0.85, 0.15) }}>{d}</span>)}</div>
          <div style={{ fontWeight: 700, lineHeight: 1.2 }}>{c.texto}<div style={{ fontSize: 12, opacity: 0.7 }}>{c.detalle}</div></div>
        </div>
      ))}
    </Hoja>
  );
}
const tiempos = (r: Resumen) => ([["Series", r.minSeries], ["Películas", r.minPelis], ["Podcasts", r.minPodcast], ["Música", r.minMusica]] as const).filter(([, v]) => v >= 1);
function Anillos({ r }: P) {
  const l = tiempos(r), total = l.reduce((a, [, v]) => a + v, 0);
  let ya = 0;
  const trozos = l.map(([, v], i) => { const de = ya; ya += (v / total) * 360; return `${t(i * 80, 0.72, 0.15)} ${de}deg ${ya}deg`; });
  return (
    <Hoja fondo={noche} color={claro}>
      <Cabeza sobre="en qué se fue el tiempo" titulo="Tu reparto" />
      <div className="m-sube" style={{ width: 250, height: 250, margin: "24px auto", borderRadius: "50%", background: `conic-gradient(${trozos.join(",")})`, display: "grid", placeItems: "center" }}>
        <div style={{ width: 160, height: 160, borderRadius: "50%", background: "#111627", display: "grid", placeItems: "center", textAlign: "center", fontSize: 30, fontWeight: 900 }}>{horas(total)}</div>
      </div>
      {l.map(([n, v], i) => <div key={n} className="m-fila" style={{ padding: "7px 34px", fontWeight: 700 }}><span><i className="m-punto" style={{ background: t(i * 80, 0.72, 0.15) }} />{n}</span><span>{horas(v)} · {Math.round((v * 100) / total)} %</span></div>)}
    </Hoja>
  );
}
function Etiqueta({ r }: P) {
  return (
    <Hoja fondo={t(100, 0.82, 0.09)} color="#000" estilo={{ padding: 22 }}>
      <div className="m-sube" style={{ background: "#fff", border: "2px solid #000", padding: "10px 14px", fontFamily: "Helvetica,Arial,sans-serif" }}>
        <div style={{ fontSize: 34, fontWeight: 900, lineHeight: 1 }}>Información nutricional</div>
        <div style={{ fontSize: 14 }}>Ración: {nombrePeriodo(r.periodo)}</div>
        <div style={{ borderTop: "10px solid #000", margin: "6px 0" }} />
        <div className="m-fila" style={{ fontSize: 24, fontWeight: 900 }}><span>Valor energético</span><span>{horas(r.minutos)}</span></div>
        {cifras(r).map((c) => <div key={c.que} className="m-fila" style={{ borderTop: "1px solid #000", padding: "6px 0" }}><b>{c.texto.charAt(0).toUpperCase() + c.texto.slice(1)}</b><span>{c.n}</span></div>)}
        {r.generos.map((g) => <div key={g.nombre} className="m-fila" style={{ borderTop: "1px solid #000", padding: "4px 0", paddingLeft: 16, fontSize: 14 }}><span>de las cuales, {g.nombre.toLowerCase()}</span><span>{g.pct} %</span></div>)}
        <div style={{ borderTop: "6px solid #000", paddingTop: 6, fontSize: 12 }}>Puede contener trazas de maratón. Valores aproximados.</div>
      </div>
    </Hoja>
  );
}
const listaLarga = (r: Resumen) => ([["artistas", r.topArtistas], ["podcasts", r.topPodcasts], ["series", r.topSeries]] as const).filter(([, l]) => l.length >= 3).sort((a, b) => b[1].length - a[1].length)[0];
function Carrera({ r }: P) {
  const [n, l] = listaLarga(r)!;
  const max = l[0].valor || 1;
  return (
    <Hoja fondo="#10131f" color={claro}>
      <Cabeza sobre={`tus ${n}`} titulo="La carrera" />
      <div style={{ padding: "14px 18px" }}>
        {l.slice(0, 7).map((x, i) => (
          <div key={x.nombre} style={{ marginTop: 14 }}>
            <div className="m-fila" style={{ fontWeight: 700 }}><span>{i + 1}. {x.nombre}</span><span style={{ whiteSpace: "nowrap" }}>{valorDe(x)}</span></div>
            <div style={{ height: 16, borderRadius: 9, background: "#ffffff14", marginTop: 5 }}><div style={{ width: `${Math.max(6, (100 * x.valor) / max)}%`, height: "100%", borderRadius: 9, background: t(i * 30, 0.7, 0.15) }} /></div>
          </div>
        ))}
      </div>
    </Hoja>
  );
}
function Equivale({ r }: P) {
  const veces = (m: number) => (r.minutos / m >= 10 ? numero(r.minutos / m) : (r.minutos / m).toFixed(1).replace(".", ",").replace(",0", ""));
  return (
    <Hoja fondo={`linear-gradient(160deg,${t(0, 0.83, 0.13)},${t(45, 0.7, 0.14)})`} color={tinta}>
      <Cabeza sobre={`${horas(r.minutos)} dan para mucho`} titulo="Es como si hubieras…" />
      {([[90, "partidos de fútbol, sin prórroga"], [155, "viajes en AVE de Málaga a Madrid"], [480, "vuelos de Madrid a Nueva York"], [539, "maratones de la trilogía de El Padrino"], [1440, "días enteros sin dormir"]] as const)
        .filter(([m]) => r.minutos >= m).slice(0, 4).map(([m, txt], i) => <div key={txt} className="m-sube" style={{ margin: "14px 18px 0", padding: "14px 18px", background: "#fffC", borderRadius: 18, rotate: `${cada([-1.5, 1.2], i)}deg` }}><b style={{ fontSize: 40, fontWeight: 900 }}>{veces(m)}</b> <span style={{ fontWeight: 700 }}>{txt}</span></div>)}
    </Hoja>
  );
}
function Cromos({ r }: P) {
  const d = variados(r).slice(0, 9);
  return (
    <Hoja fondo={papel} color={tinta}>
      <Cabeza sobre={nombrePeriodo(r.periodo)} titulo="Tu álbum de cromos" />
      <div style={{ display: "grid", gridTemplateColumns: "repeat(3,minmax(0,1fr))", gap: 10, padding: "16px 14px" }}>
        {Array.from({ length: 9 }, (_, i) => d[i]).map((x, i) => x
          ? <div key={i} className="m-sube" style={{ background: "#fff", padding: 4, border: `3px solid ${t(i * 40, 0.65, 0.14)}`, borderRadius: 8, rotate: `${cada([-2, 1, 2, -1], i)}deg` }}><Foto {...x} alto={104} /><div style={{ fontSize: 11, fontWeight: 900, height: 28, overflow: "hidden", marginTop: 3 }}>{x.nombre}</div></div>
          : <div key={i} style={{ border: `2px dashed ${tinta}44`, borderRadius: 8, minHeight: 142, display: "grid", placeItems: "center", fontWeight: 900, opacity: 0.4 }}>nº {i + 1}</div>)}
      </div>
    </Hoja>
  );
}

// ---------- Fechas ----------
function Calendario({ r }: P) {
  const dias = new Set(r.eventos.map((e) => new Date(e.at).toDateString()));
  const meses = [...new Set(r.eventos.map((e) => { const f = new Date(e.at); return f.getFullYear() * 12 + f.getMonth(); }))].sort((a, b) => a - b).slice(-12);
  const uno = meses.length === 1;
  return (
    <Hoja fondo="#F4F6FB" color="#0F172A">
      <Cabeza sobre="los días marcados" titulo="Tu calendario" />
      <div style={{ display: "grid", gridTemplateColumns: uno ? "1fr" : "1fr 1fr", gap: 14, padding: "14px 16px" }}>
        {meses.map((m) => {
          const a = Math.floor(m / 12), mm = m % 12, hueco = (new Date(a, mm, 1).getDay() + 6) % 7;
          return (
            <div key={m} className="m-sube" style={{ background: "#fff", borderRadius: 14, padding: 10, boxShadow: "0 6px 14px #1e1b4b1f" }}>
              <b style={{ fontSize: uno ? 20 : 13 }}>{mesDe(new Date(a, mm, 1).getTime())}</b>
              <div className="m-mini-cal" style={{ fontSize: uno ? 15 : 9 }}>
                {Array.from({ length: hueco }, (_, i) => <span key={`h${i}`} />)}
                {Array.from({ length: new Date(a, mm + 1, 0).getDate() }, (_, i) => { const si = dias.has(new Date(a, mm, i + 1).toDateString()); return <span key={i} style={si ? { background: t(i * 4, 0.55, 0.16), color: "#fff", fontWeight: 900 } : undefined}>{i + 1}</span>; })}
              </div>
            </div>
          );
        })}
      </div>
      {uno && repartir(r.eventos, 5).map((e, i) => <div key={i} style={{ padding: "4px 24px", fontSize: 14 }}><b>{fechaCorta(e.at)}</b> · {e.titulo}</div>)}
    </Hoja>
  );
}
function Cuaderno({ r }: P) {
  return (
    <Hoja fondo="repeating-linear-gradient(#FBF6E8 0 31px,#B9C9DA 31px 32px)" color="#1c2a52" estilo={{ padding: "0 18px 32px 46px", borderRadius: 8, boxShadow: "inset 34px 0 0 -32px #d9534f" }}>
      <div className="m-mano" style={{ fontSize: 38, lineHeight: "64px" }}>Querido diario:</div>
      {repartir(r.eventos, 12).map((e, i) => <div key={i} className="m-mano" style={{ fontSize: 22, lineHeight: "32px" }}><b>{fechaCorta(e.at)}.</b> {e.titulo}</div>)}
    </Hoja>
  );
}
function Negativos({ r }: P) {
  return (
    <Hoja fondo="#0c0a09" color={claro}>
      <Cabeza sobre="revelado" titulo="El carrete" />
      <div className="m-carrete">
        {repartir(r.eventos, 8).map((e, i) => <div key={i} className="m-sube" style={{ padding: "8px 0" }}><Foto arte={e.arte} tono={e.tono} imagen={e.imagen} alto={150} /><div className="m-fila" style={{ fontSize: 12, fontFamily: "ui-monospace,monospace", color: "#f3b35c", marginTop: 4 }}><span>{String(i + 1).padStart(2, "0")}A · {fechaCorta(e.at)}</span><span style={{ textAlign: "right" }}>{e.titulo}</span></div></div>)}
      </div>
    </Hoja>
  );
}
function Chat({ r }: P) {
  const di = (e: Evento) => (e.que === "libros" ? `He terminado «${e.titulo}» 📖` : e.que === "pelis" ? `He visto «${e.titulo}» 🍿` : `${e.titulo} · ${e.detalle}`);
  return (
    <Hoja fondo={t(0, 0.24, 0.04)} color={claro} estilo={{ padding: "0 14px 30px" }}>
      <Cabeza sobre="tú contigo" titulo="La conversación" />
      {repartir(r.eventos, 8).map((e, i) => (
        <div key={i} className="m-sube" style={{ display: "flex", flexDirection: "column", alignItems: i % 2 ? "flex-end" : "flex-start", marginTop: 12 }}>
          <div style={{ maxWidth: "82%", padding: "10px 14px", borderRadius: 18, background: i % 2 ? t(0, 0.82, 0.12) : "#fff", color: tinta, fontWeight: 600 }}>{di(e)}<div style={{ fontSize: 11, opacity: 0.6, textAlign: "right" }}>{fechaCorta(e.at)}</div></div>
        </div>
      ))}
    </Hoja>
  );
}
function Extremos({ r }: P) {
  const a = r.eventos[0], b = r.eventos[r.eventos.length - 1];
  return (
    <Hoja fondo={`linear-gradient(180deg,${t(-50, 0.34, 0.1)},${t(120, 0.3, 0.09)})`} color="#fff">
      <Cabeza sobre="así empezó, así acabó" titulo="De principio a fin" />
      {([["Lo primero", a, -3], ["Lo último", b, 3]] as const).map(([n, e, g]) => (
        <div key={n} style={{ padding: "22px 46px 0" }}><div className="m-mano" style={{ fontSize: 28, textAlign: g < 0 ? "left" : "right" }}>{n}</div><Pol de={e} alto={190} titulo={e.titulo} sub={`${fechaCorta(e.at)} · ${e.detalle}`} giro={g} cinta /></div>
      ))}
      <div className="m-mano" style={{ textAlign: "center", fontSize: 24, paddingTop: 22 }}>y entre medias, {r.eventos.length - 2} momentos más</div>
    </Hoja>
  );
}

// ---------- Curiosidades ----------
/** Las de la Wikipedia primero. */
const curio = (r: Resumen) => [...r.curiosidades].sort((a, b) => Number(b.fuente === "Wikipedia") - Number(a.fuente === "Wikipedia"));
function Enciclopedia({ r }: P) {
  return (
    <Hoja fondo="#fff" color="#202122" estilo={{ padding: "24px 20px 30px", fontFamily: "Georgia,serif" }}>
      <div style={{ fontSize: 28, borderBottom: "1px solid #a2a9b1" }}>{curio(r).some((c) => c.fuente === "Wikipedia") ? "De tu enciclopedia" : "Tu enciclopedia"}</div>
      {curio(r).slice(0, 3).map((c, i) => (
        <div key={i} style={{ marginTop: 18, overflow: "hidden" }}>
          {c.imagen && <div style={{ float: "right", width: 100, border: "1px solid #c8ccd1", padding: 3, margin: "0 0 8px 12px" }}><Foto arte={c.arte} tono={c.tono} imagen={c.imagen} alto={130} /></div>}
          <div style={{ fontSize: 20, fontWeight: 700 }}>{c.titulo}</div><p style={{ lineHeight: 1.55, margin: "6px 0" }}>{c.texto}</p><small style={{ color: "#54595d" }}>Fuente: {c.fuente}</small>
        </div>
      ))}
    </Hoja>
  );
}
function Postits({ r }: P) {
  return (
    <Hoja fondo="#2f3a44" color={tinta}>
      <div style={{ color: claro }}><Cabeza sobre="para que no se te olvide" titulo="La pared de notas" /></div>
      <div style={{ padding: "12px 16px", display: "flex", flexDirection: "column", gap: 16 }}>
        {curio(r).slice(0, 5).map((c, i) => <div key={i} className="m-sube" style={{ width: "86%", alignSelf: i % 2 ? "flex-end" : "flex-start", background: cada(["#FDE9A9", "#C9EBCB", "#F9C9D6", "#C5DEF8"], i), padding: "14px 16px", rotate: `${cada([-2.5, 2, -1, 3], i)}deg`, boxShadow: "0 10px 18px #0006" }}><div className="m-mano" style={{ fontSize: 24, lineHeight: 1 }}>{c.titulo}</div><div style={{ fontSize: 14, marginTop: 6 }}>{c.texto}</div><small style={{ opacity: 0.6 }}>{c.fuente}</small></div>)}
      </div>
    </Hoja>
  );
}
function Titular({ r }: P) {
  const c = curio(r)[0];
  return (
    <Hoja fondo={`linear-gradient(150deg,${t(150, 0.42, 0.13)},#0b0a12)`} color="#fff" estilo={{ padding: "34px 24px" }}>
      <div style={{ fontSize: 90, lineHeight: 0.8, fontFamily: "Georgia,serif", color: t(150, 0.85, 0.12) }}>“</div>
      <div style={{ fontSize: c.texto.length > 150 ? 24 : 30, fontWeight: 900, lineHeight: 1.18 }}>{c.texto}</div>
      <div style={{ padding: "26px 50px 0" }}><Pol de={c} alto={220} titulo={c.titulo} sub={c.fuente} giro={3} cinta /></div>
    </Hoja>
  );
}
const duelistas = (r: Resumen) => [r.topArtistas, r.topPodcasts, r.topSeries].find((l) => l.length >= 2);
function Duelo({ r }: P) {
  const [a, b] = duelistas(r)!;
  const pa = Math.round((100 * a.valor) / (a.valor + b.valor || 1));
  return (
    <Hoja fondo="#120d1c" color={claro}>
      <Cabeza sobre="cara a cara" titulo="El duelo" />
      <div className="m-dos" style={{ alignItems: "center" }}>
        <Pol de={a} alto={150} titulo={a.nombre} sub={valorDe(a)} giro={-4} /><b style={{ flex: "none", fontSize: 26 }}>VS</b><Pol de={b} alto={130} titulo={b.nombre} sub={valorDe(b)} giro={4} />
      </div>
      <div style={{ display: "flex", margin: "14px 18px", height: 34, borderRadius: 999, overflow: "hidden", fontWeight: 900, textAlign: "center", lineHeight: "34px", color: tinta }}><div style={{ width: `${pa}%`, background: t(0, 0.78, 0.14) }}>{pa} %</div><div style={{ flex: 1, background: t(160, 0.78, 0.12) }}>{100 - pa} %</div></div>
      <div className="m-mano" style={{ textAlign: "center", fontSize: 28 }}>Gana {a.nombre}{pa < 55 ? ", por los pelos" : pa > 75 ? ", sin despeinarse" : ""}</div>
    </Hoja>
  );
}

// ---------- Cierres ----------
function Carta({ r, alCompartir }: Cierre) {
  const d = destacados(r);
  return (
    <Hoja fondo="linear-gradient(180deg,#5b4330,#2a1f17)" color={tinta} estilo={{ padding: "26px 18px" }}>
      <div className="m-sube m-mano" style={{ background: papel, padding: "24px 22px", fontSize: 24, lineHeight: 1.3, boxShadow: "0 18px 34px #0008" }}>
        <p>Querido yo del futuro:</p>
        <p>En {nombrePeriodo(r.periodo)} te dio tiempo a {resumenLinea(r).toLowerCase().replaceAll(" · ", ", ")}.</p>
        {d[0] && <p>Lo que más se te quedó fue «{d[0].x.nombre}»{d[1] ? `, y también «${d[1].x.nombre}»` : ""}.</p>}
        {r.pendientes.masViejo && <p>Acuérdate de «{r.pendientes.masViejo.nombre}», que sigue esperando.</p>}
        <p style={{ textAlign: "right" }}>Un abrazo, tú.</p>
      </div>
      <Compartir alCompartir={alCompartir} />
    </Hoja>
  );
}
function Diploma({ r, alCompartir }: Cierre) {
  const titulo = r.minPodcast >= Math.max(r.minMusica, r.minSeries + r.minPelis) && r.minPodcast > 0 ? "Oyente de podcasts" : r.minMusica > r.minSeries + r.minPelis ? "Melómano de guardia" : r.minSeries > r.minPelis ? "Maratonista de series" : r.minPelis > 0 ? "Cinéfilo de sofá" : "Devorador de libros";
  return (
    <Hoja fondo={t(0, 0.3, 0.06)} color={tinta} estilo={{ padding: "26px 18px" }}>
      <div className="m-sube" style={{ background: "#FBF6E8", border: "3px double #9a7b2f", outline: "8px solid #FBF6E8", padding: "26px 18px", textAlign: "center", fontFamily: "Georgia,serif" }}>
        <div style={{ letterSpacing: ".35em", fontSize: 12 }}>DIPLOMA</div>
        <div style={{ fontSize: 32, fontWeight: 700, margin: "10px 0" }}>{titulo}</div>
        <div style={{ fontSize: 14 }}>Otorgado por méritos demostrados en {nombrePeriodo(r.periodo)}: {horas(r.minutos)} y {r.dias} días activos.</div>
        <div style={{ width: 84, height: 84, margin: "18px auto 0", borderRadius: "50%", background: "radial-gradient(circle,#e6c25a,#a9802a)", border: "4px dashed #FBF6E8", display: "grid", placeItems: "center", fontWeight: 900, fontSize: 28 }}>★</div>
        <div className="m-mano" style={{ fontSize: 24 }}>Mementos</div>
      </div>
      <Compartir alCompartir={alCompartir} />
    </Hoja>
  );
}
function Pasaporte({ r, alCompartir }: Cierre) {
  return (
    <Hoja fondo="#4a1220" color={tinta} estilo={{ padding: "26px 16px" }}>
      <div className="m-sube" style={{ background: "#F2E9D8", borderRadius: 14, padding: "20px 14px 26px" }}>
        <div style={{ textAlign: "center", fontWeight: 900, letterSpacing: ".3em", fontSize: 12 }}>PASAPORTE · {nombrePeriodo(r.periodo).toUpperCase()}</div>
        <div style={{ display: "flex", flexWrap: "wrap", justifyContent: "center", gap: 14, marginTop: 18 }}>
          {cifras(r).map((c, i) => <div key={c.que} style={{ width: 124, height: 124, borderRadius: i % 2 ? 18 : "50%", border: `4px double ${t(i * 75, 0.45, 0.17)}`, color: t(i * 75, 0.4, 0.17), rotate: `${cada([-9, 7, -4, 11, -6], i)}deg`, display: "grid", placeContent: "center", textAlign: "center", padding: 8 }}><b style={{ fontSize: 30, fontWeight: 900 }}>{c.n}</b><small style={{ fontWeight: 700, textTransform: "uppercase", fontSize: 10 }}>{c.texto}</small></div>)}
        </div>
        <div className="m-mano" style={{ textAlign: "center", fontSize: 24, marginTop: 18 }}>sellado en todas las fronteras</div>
      </div>
      <Compartir alCompartir={alCompartir} />
    </Hoja>
  );
}

export const PLANTILLAS2 = {
  cartel: Cartel, postal: Postal, corcho: Corcho, marquesina: Marquesina,
  marcador: Marcador, anillos: Anillos, etiqueta: Etiqueta, carrera: Carrera, equivale: Equivale, cromos: Cromos,
  calendario: Calendario, cuaderno: Cuaderno, negativos: Negativos, chat: Chat, extremos: Extremos,
  enciclopedia: Enciclopedia, postits: Postits, titular: Titular, duelo: Duelo,
  carta: Carta, diploma: Diploma, pasaporte: Pasaporte,
};
export const sirve2: Partial<Record<string, (r: Resumen) => boolean>> = {
  cartel: (r) => variados(r).length >= 3, postal: (r) => variados(r).length >= 4, corcho: (r) => variados(r).length >= 3, marquesina: (r) => destacados(r).length >= 2,
  anillos: (r) => tiempos(r).length >= 2, carrera: (r) => !!listaLarga(r), equivale: (r) => r.minutos >= 180, cromos: (r) => variados(r).length >= 4,
  calendario: (r) => r.eventos.length >= 3, cuaderno: (r) => r.eventos.length >= 3, negativos: (r) => r.eventos.length >= 3, chat: (r) => r.eventos.length >= 3, extremos: (r) => r.eventos.length >= 3,
  enciclopedia: (r) => r.curiosidades.length >= 2, postits: (r) => r.curiosidades.length >= 3, titular: (r) => r.curiosidades.length >= 1, duelo: (r) => !!duelistas(r),
};
