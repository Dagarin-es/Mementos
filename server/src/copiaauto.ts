// Copia de seguridad automática del servidor: cada N horas guarda el mismo .json de «Copia de seguridad» en una carpeta.
// Siempre incluye el diario (series, películas, escuchas). Conserva las últimas copias. Independiente de la app.
import { mkdirSync, readdirSync, unlinkSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { DATA_DIR, db } from "./db.js";
import { exportBackup } from "./store.js";

const leer = (k: string) => (db.prepare("SELECT value FROM settings WHERE key = ?").get(k) as { value: string } | undefined)?.value;
const escribir = (k: string, v: string) => db.prepare("INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value").run(k, v);
export const CARPETA_DEFECTO = join(DATA_DIR, "copias-auto");
const CONSERVAR = 14;

export interface AjustesCopia { horas: number; carpeta: string; ultima: number; ultimoError: string }
export function ajustes(): AjustesCopia {
  return { horas: Math.max(0, Number(leer("copia_auto_horas") ?? 0) || 0), carpeta: leer("copia_auto_carpeta") || CARPETA_DEFECTO, ultima: Number(leer("copia_auto_ultima") ?? 0) || 0, ultimoError: leer("copia_auto_error") ?? "" };
}
export function guardar(b: { horas?: unknown; carpeta?: unknown }): AjustesCopia {
  if (b.horas !== undefined) {
    const h = Number(b.horas);
    if (!Number.isFinite(h) || h < 0 || h > 24 * 90) throw new Error("Las horas van de 0 (apagada) a 2160");
    escribir("copia_auto_horas", String(Math.round(h)));
  }
  if (b.carpeta !== undefined) {
    const c = String(b.carpeta).trim();
    if (c.includes("\0")) throw new Error("Carpeta no válida");
    escribir("copia_auto_carpeta", c);
  }
  return ajustes();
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
    if (a.horas > 0 && Date.now() - a.ultima >= a.horas * 3600_000) { try { hacerCopia(); } catch { /* queda el error en ajustes */ } }
  };
  temporizador = setInterval(comprobar, 15 * 60_000); temporizador.unref();
  setTimeout(comprobar, 30_000).unref();
}
