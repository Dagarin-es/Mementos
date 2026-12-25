// La nota escrita de cada día. Se junta con la app por fecha de cambio: en cada día gana lo último que se escribió.
// Borrar es dejar el texto vacío (así el borrado también viaja).
import { db, tx } from "./db.js";

export type Notas = Record<string, { t: string; at: number }>;
const DIA = /^\d{4}-\d{2}-\d{2}$/;
const MAX = 2000;

export function todas(): Notas {
  const l = db.prepare("SELECT dia, texto, at FROM day_notes").all() as { dia: string; texto: string; at: number }[];
  return Object.fromEntries(l.map((n) => [n.dia, { t: n.texto, at: n.at }]));
}
export const textos = (): Record<string, string> => Object.fromEntries(Object.entries(todas()).filter(([, n]) => n.t).map(([d, n]) => [d, n.t]));

const escribir = (dia: string, t: string, at: number) =>
  db.prepare("INSERT INTO day_notes (dia, texto, at) VALUES (?, ?, ?) ON CONFLICT(dia) DO UPDATE SET texto = excluded.texto, at = excluded.at WHERE excluded.at > day_notes.at").run(dia, t.slice(0, MAX), at);

export function poner(dia: string, texto: string, at = Date.now()) {
  if (!DIA.test(dia)) throw new Error("Día no válido");
  escribir(dia, texto.trim(), at);
  return { ok: true };
}

/** Recibe las de la app (o las de una copia) y devuelve el resultado de juntarlas. */
export function unir(otras: unknown): Notas {
  if (otras && typeof otras === "object") tx(() => {
    for (const [dia, n] of Object.entries(otras as Record<string, { t?: unknown; at?: unknown }>)) {
      if (DIA.test(dia) && typeof n?.t === "string" && typeof n.at === "number" && n.at > 0) escribir(dia, n.t, n.at);
    }
  });
  return todas();
}
