// Valoración: de 1 a 10 estrellas enteras (0 = sin nota), como en Trakt y en Navidrome. Episodios y canciones.
import { useState, useSyncExternalStore } from "react";
import { api, type Cancion } from "./api";

const PATH = "M12 2.6l2.9 6 6.6.9-4.8 4.6 1.2 6.5L12 17.4l-5.9 3.2 1.2-6.5L2.5 9.5l6.6-.9z";

/** 7 → «7»; una media como 7,25 → «7,3» */
export const notaTxt = (n: number) => n.toLocaleString("es-ES", { maximumFractionDigits: 1 });

const Estrella = ({ llena, size }: { llena: boolean; size: number }) => (
  <svg className={`estrella${llena ? " llena" : ""}`} viewBox="0 0 24 24" width={size} height={size} aria-hidden="true"><path d={PATH} /></svg>
);

/** Diez estrellas. Con `onChange` se pueden pulsar; pulsar la misma nota otra vez la quita. En una media se redondea para pintarla. */
export function Estrellas({ valor, onChange, size = 24, texto = true }: { valor: number; onChange?: (n: number) => void; size?: number; texto?: boolean }) {
  // La estrella sobre la que está el ratón (0 = ninguna): se ve cómo quedaría la nota antes de pulsar
  const [sobre, setSobre] = useState(0);
  return (
    <span className="estrellas" role={onChange ? "group" : "img"} aria-label={valor > 0 ? `Nota: ${notaTxt(valor)} de 10` : "Sin nota"} onPointerLeave={() => setSobre(0)}>
      {Array.from({ length: 10 }, (_, i) => (
        <span key={i} className="estrella-caja">
          <Estrella llena={(sobre || Math.round(valor)) > i} size={size} />
          {sobre === i + 1 && <span className="estrella-num" aria-hidden="true">{i + 1}</span>}
          {onChange && <button type="button" className="estrella-boton" aria-label={`${i + 1} de 10`} onPointerEnter={(e) => e.pointerType === "mouse" && setSobre(i + 1)} onClick={() => onChange(valor === i + 1 ? 0 : i + 1)} />}
        </span>
      ))}
      {texto && <span className="estrellas-nota">{valor > 0 ? notaTxt(valor) : "Sin nota"}</span>}
    </span>
  );
}

/** Una estrella y la nota, para las listas. No pinta nada si no hay nota. */
export function NotaChip({ valor, media = false, n }: { valor?: number | null; media?: boolean; n?: number }) {
  if (!valor || valor <= 0) return null;
  return (
    <span className="nota-chip" title={media ? `Nota media de ${n ?? "sus"} episodios valorados` : "Tu nota"}>
      <svg viewBox="0 0 24 24" width="12" height="12" aria-hidden="true"><path d={PATH} /></svg>{notaTxt(valor)}
    </span>
  );
}

// ───────── Notas de las canciones (las guarda el servidor de Mementos y se mandan a Navidrome) ─────────
let mapa = new Map<string, number>();
let cargado = false, cargando = false;
const oyentes = new Set<() => void>();
let version = 0;
const avisar = () => { version++; oyentes.forEach((l) => l()); };

function cargar() {
  if (cargado || cargando) return;
  cargando = true;
  api.notasMusica(1).then((l) => { mapa = new Map(l.map((n) => [n.song_id, n.rating])); cargado = true; avisar(); }, () => {}).finally(() => { cargando = false; });
}
/** Se vuelve a leer del servidor la próxima vez que se pida (p. ej. al volver a Música). */
export const olvidarNotasMusica = () => { cargado = false; };

/** Las notas de las canciones, que se actualizan solas al cambiar una. */
export function useNotasMusica(): (id: string) => number {
  useSyncExternalStore((l) => { oyentes.add(l); cargar(); return () => oyentes.delete(l); }, () => version);
  return (id) => mapa.get(id) ?? 0;
}
export const notaDeCancion = (id: string) => mapa.get(id) ?? 0;

export async function ponerNotaCancion(c: Cancion, nota: number): Promise<{ navidrome: boolean }> {
  const antes = mapa.get(c.id) ?? 0;
  if (nota > 0) mapa.set(c.id, nota); else mapa.delete(c.id);
  avisar();
  try {
    return await api.notaCancion({ id: c.id, nota, titulo: c.titulo, artista: c.artista, album: c.album, albumId: c.albumId, caratula: c.caratula, segundos: c.segundos });
  } catch (e) {
    if (antes > 0) mapa.set(c.id, antes); else mapa.delete(c.id);
    avisar();
    throw e;
  }
}
