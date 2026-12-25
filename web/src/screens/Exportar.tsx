import { useEffect, useState } from "react";
import { api, type SubidaTrakt } from "../api";
import { confirmar } from "../ui";

const FORMATOS = [
  { url: "/api/exportar/trakt", nombre: "Series y películas para Trakt", detalle: "CSV para subirlo tú en app.trakt.tv/settings/data, sin conectar la cuenta. Sin las series dejadas.", fichero: "mementos-trakt.csv" },
  { url: "/api/exportar/letterboxd", nombre: "Películas para Letterboxd", detalle: "CSV con fecha, nota y las veces que la has vuelto a ver.", fichero: "mementos-letterboxd.csv" },
  { url: "/api/exportar/goodreads", nombre: "Libros para StoryGraph o Goodreads", detalle: "CSV en formato Goodreads.", fichero: "mementos-libros-goodreads.csv" },
  { url: "/api/opml", nombre: "Podcasts (OPML)", detalle: "Para cualquier app de podcasts, con tus listas como carpetas.", fichero: "mementos.opml" },
  { url: "/api/exportar/m3u", nombre: "Playlists de música (M3U)", detalle: "Un fichero por playlist, en un zip.", fichero: "mementos-playlists.zip" },
  { url: "/api/exportar/csv", nombre: "Todo para Excel o Sheets", detalle: "Series, capítulos, películas, libros y escuchas, en un zip.", fichero: "mementos-hojas.zip" },
];

/** Ajustes → General → Sincronización: sacar lo tuyo a otras aplicaciones. */
export function ExportarCard() {
  const [ocupado, setOcupado] = useState("");
  const [aviso, setAviso] = useState<string | null>(null);
  const [trakt, setTrakt] = useState(false);
  const [subida, setSubida] = useState<SubidaTrakt | null>(null);
  useEffect(() => {
    api.trakt().then((t) => setTrakt(t.conectado), () => {});
    api.traktSubida().then(setSubida, () => {});
  }, []);
  useEffect(() => {
    if (subida?.estado !== "corriendo") return;
    const t = setInterval(() => api.traktSubida().then(setSubida, () => {}), 1500);
    return () => clearInterval(t);
  }, [subida?.estado]);

  // Se baja con fetch para poder decir qué ha fallado en vez de guardar un fichero con el error dentro
  const bajar = async (f: (typeof FORMATOS)[number]) => {
    setOcupado(f.url); setAviso(null);
    try {
      const r = await fetch(f.url, { credentials: "same-origin" });
      if (!r.ok) throw new Error((await r.json().catch(() => null))?.error ?? `Error ${r.status}`);
      const url = URL.createObjectURL(await r.blob());
      const a = document.createElement("a");
      a.href = url; a.download = f.fichero; a.click();
      setTimeout(() => URL.revokeObjectURL(url), 10_000);
    } catch (e) { setAviso(`No se pudo exportar: ${(e as Error).message}`); }
    setOcupado("");
  };
  const subir = async () => {
    if (!await confirmar({ titulo: "¿Subir todo a Trakt?", texto: "Se añadirá a tu cuenta de Trakt lo que allí falta. Para quitarlo después habría que hacerlo en Trakt.", aceptar: "Subir" })) return;
    try { setSubida(await api.traktSubirTodo()); } catch (e) { setAviso((e as Error).message); }
  };

  return (
    <section className="card">
      <h2>Exportar</h2>
      <p className="muted small">Saca tus datos para usarlos en otras aplicaciones.</p>
      {FORMATOS.map((f) => (
        <div key={f.url} className="exportar-fila">
          <div><strong>{f.nombre}</strong><p className="muted small">{f.detalle}</p></div>
          <button disabled={ocupado === f.url} onClick={() => bajar(f)} aria-label={`Descargar ${f.nombre}`}>{ocupado === f.url ? "Preparando…" : "Descargar"}</button>
        </div>
      ))}
      {aviso && <p className="error">{aviso}</p>}
      <h3>Trakt</h3>
      <p className="muted small">Sube lo que tienes aquí y allí no: visionados con su fecha, notas y pendientes. No borra ni duplica nada.</p>
      <button disabled={!trakt || subida?.estado === "corriendo"} onClick={subir}>Subir todo a Trakt</button>
      {!trakt && <p className="muted small">Antes hay que conectar Trakt en Ajustes → Series y pelis.</p>}
      {subida && subida.estado !== "libre" && <p className="muted small">{subida.mensaje}{subida.estado === "corriendo" && subida.total > 0 ? ` ${subida.hechos} de ${subida.total}` : ""}</p>}
    </section>
  );
}
