// Copia de seguridad automática del servidor: cada día o semana, a la hora elegida, guarda el mismo .json de «Copia de seguridad» en una carpeta.
// Siempre incluye el diario (series, películas, escuchas). Conserva las últimas copias. Independiente de la app.
import { mkdirSync, readdirSync, unlinkSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { DATA_DIR, db } from "./db.js";
import { exportBackup } from "./store.js";

const leer = (k: string) => (db.prepare("SELECT value FROM settings WHERE key = ?").get(k) as { value: string } | undefined)?.value;
const escribir = (k: string, v: string) => db.prepare("INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value").run(k, v);
export const CARPETA_DEFECTO = join(DATA_DIR, "copias-auto");
const CONSERVAR = 14;

/** frecuencia: 0 = apagada, 1 = cada día, 7 = cada semana. dia: 1 = lunes … 7 = domingo (solo semanal). hora: 0-23. */
export interface AjustesCopia { frecuencia: number; hora: number; dia: number; carpeta: string; ultima: number; ultimoError: string }
export function ajustes(): AjustesCopia {
  let frecuencia = Number(leer("copia_auto_frecuencia"));
  if (leer("copia_auto_frecuencia") === undefined) { const h = Number(leer("copia_auto_horas") ?? 0) || 0; frecuencia = h <= 0 ? 0 : h >= 168 ? 7 : 1; } // antes se guardaba en horas
  const hora = Number(leer("copia_auto_hora") ?? 3); const dia = Number(leer("copia_auto_dia") ?? 7);
  return {
    frecuencia: [0, 1, 7].includes(frecuencia) ? frecuencia : 0, hora: Number.isInteger(hora) && hora >= 0 && hora <= 23 ? hora : 3, dia: Number.isInteger(dia) && dia >= 1 && dia <= 7 ? dia : 7,
    carpeta: leer("copia_auto_carpeta") || CARPETA_DEFECTO, ultima: Number(leer("copia_auto_ultima") ?? 0) || 0, ultimoError: leer("copia_auto_error") ?? "",
  };
}
export function guardar(b: { frecuencia?: unknown; hora?: unknown; dia?: unknown; carpeta?: unknown }): AjustesCopia {
  if (b.frecuencia !== undefined) {
    const f = Number(b.frecuencia);
    if (![0, 1, 7].includes(f)) throw new Error("La frecuencia es 0 (apagada), 1 (cada día) o 7 (cada semana)");
    escribir("copia_auto_frecuencia", String(f));
  }
  if (b.hora !== undefined) {
    const h = Number(b.hora);
    if (!Number.isInteger(h) || h < 0 || h > 23) throw new Error("La hora va de 0 a 23");
    escribir("copia_auto_hora", String(h));
  }
  if (b.dia !== undefined) {
    const d = Number(b.dia);
    if (!Number.isInteger(d) || d < 1 || d > 7) throw new Error("El día va de 1 (lunes) a 7 (domingo)");
    escribir("copia_auto_dia", String(d));
  }
  if (b.carpeta !== undefined) {
    const c = String(b.carpeta).trim();
    if (c.includes("\0")) throw new Error("Carpeta no válida");
    escribir("copia_auto_carpeta", c);
  }
  return ajustes();
}

/** Última vez que tocaba hacer la copia según lo elegido (a su hora; si es semanal, en su día). */
export function ultimaProgramada(a: AjustesCopia, ahora: Date = new Date()): number {
  const d = new Date(ahora); d.setHours(a.hora, 0, 0, 0);
  if (a.frecuencia === 7) { const hoyIso = ((d.getDay() + 6) % 7) + 1; d.setDate(d.getDate() - ((hoyIso - a.dia + 7) % 7)); }
  if (d.getTime() > ahora.getTime()) d.setDate(d.getDate() - (a.frecuencia === 7 ? 7 : 1));
  return d.getTime();
}

/** Guarda una copia ahora. Devuelve el nombre del fichero. */
export function hacerCopia(): string {
  const a = ajustes();
  try {
    mkdirSync(a.carpeta, { recursive: true });
    const d = new Date(); const p = (n: number) => String(n).padStart(2, "0");
    const nombre = `mementos-copia-${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}-${p(d.getHours())}${p(d.getMinutes())}.json`;
    writeFileSync(join(a.carpeta, nombre), JSON.stringify(exportBackup()), { mode: 0o600 });
    const viejas = readdirSync(a.carpeta).filter((f) => /^mementos-copia-.*\.json$/.test(f)).sort();
    for (const f of viejas.slice(0, Math.max(0, viejas.length - CONSERVAR))) { try { unlinkSync(join(a.carpeta, f)); } catch { /* ya no está */ } }
    escribir("copia_auto_ultima", String(Date.now())); escribir("copia_auto_error", "");
    return nombre;
  } catch (e) {
    escribir("copia_auto_error", (e as Error).message);
    throw e;
  }
}

let temporizador: NodeJS.Timeout | undefined;
/** Revisa cada 15 minutos si toca hacer la copia. */
export function iniciarAuto() {
  if (temporizador) return;
  const comprobar = () => {
    const a = ajustes();
    if (a.frecuencia > 0 && a.ultima < ultimaProgramada(a)) { try { hacerCopia(); } catch { /* queda el error en ajustes */ } }
  };
  temporizador = setInterval(comprobar, 15 * 60_000); temporizador.unref();
  setTimeout(comprobar, 30_000).unref();
}
