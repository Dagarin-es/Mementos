// La primera pantalla de Mementos: de quién y de cuándo.
import { nombrePeriodo, type Resumen } from "./calculo";
import { Cabeza, Pol, destacados } from "./plantillas";

export function Portada({ r, quien }: { r: Resumen; quien: string }) {
  const d = destacados(r);
  const que = { anio: "tu año", mes: "tu mes", semana: "tu semana", medida: "esos días" }[r.periodo.tipo];
  const cuando = nombrePeriodo(r.periodo);
  const titulo = r.periodo.tipo === "anio" ? `El ${cuando}${quien ? ` de ${quien}` : ""}` : `${cuando.charAt(0).toUpperCase()}${cuando.slice(1)}`;
  return (
    <section className="m-hoja m-mesa m-portada">
      <Cabeza sobre={`los recuerdos de ${que}`} titulo="Mementos" />
      <div style={{ padding: "8px 40px 0" }}><Pol de={d[0]?.x ?? { arte: "disco", tono: 0 }} alto={250} titulo={titulo} sub={r.periodo.tipo === "anio" ? "lo que viste, oíste y leíste" : quien} giro={-3} cinta /></div>
      <div className="m-dos">{d.slice(1, 3).map((y, i) => <Pol key={y.que} de={y.x} alto={100} titulo={y.x.nombre} sub={y.que} giro={i ? -4 : 5} />)}</div>
      <div className="m-mano" style={{ textAlign: "center", fontSize: 26 }}>toca para empezar →</div>
    </section>
  );
}
