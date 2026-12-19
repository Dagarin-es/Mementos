// Editar etiquetas de las canciones escribiendo en los archivos (con ffmpeg), guardando antes una copia para poder deshacer.
// Navidrome no toca los archivos: lo cambiado se ve cuando reescanea (se le pide un escaneo al terminar).
import { spawn, spawnSync } from "node:child_process";
import { accessSync, constants, copyFileSync, existsSync, mkdirSync, readdirSync, readFileSync, renameSync, rmSync, statSync, writeFileSync, chmodSync } from "node:fs";
import { basename, dirname, extname, join, resolve, sep } from "node:path";
import { randomBytes } from "node:crypto";
import { DATA_DIR } from "./db.js";
import { subsonicJson } from "./musica.js";

export const carpetaMusica = () => process.env.MUSICA_DIR || "/musica";
const carpetaCopias = () => join(DATA_DIR, "etiquetas-copia");
const LOTES_MAX = 10;

/** Campo de Mementos → clave de ffmpeg. */
export const CAMPOS: Record<string, string> = { title: "title", artist: "artist", album: "album", albumArtist: "album_artist", year: "date", genre: "genre", track: "track", disc: "disc" };

/** Limpia y comprueba los cambios pedidos; solo pasan los campos conocidos con valor. */
export function validarCampos(c: Record<string, unknown>): Record<string, string> {
  const out: Record<string, string> = {};
  for (const [k, v] of Object.entries(c ?? {})) {
    if (!(k in CAMPOS) || v === null || v === undefined) continue;
    const t = String(v).replace(/[\u0000-\u001f\u007f]/g, " ").trim();
    if (t === "") continue;
    if (t.length > 300) throw new Error(`«${k}» es demasiado largo`);
    if (k === "year" && !/^\d{4}$/.test(t)) throw new Error("El año debe tener 4 cifras");
    if ((k === "track" || k === "disc") && !/^\d{1,3}(\/\d{1,3})?$/.test(t)) throw new Error(`«${k}» debe ser un número (o 3/12)`);
    out[k] = t;
  }
  if (Object.keys(out).length === 0) throw new Error("No hay nada que cambiar");
  return out;
}

/** Argumentos de ffmpeg: copia el audio tal cual y cambia solo las etiquetas dadas. */
export function argsFfmpeg(entrada: string, salida: string, campos: Record<string, string>): string[] {
  const ext = extname(entrada).toLowerCase();
  return [
    "-nostdin", "-v", "error", "-y", "-i", entrada, "-map", "0:a", "-map", "0:v?", "-c", "copy", "-map_metadata", "0",
    ...Object.entries(campos).flatMap(([k, v]) => ["-metadata", `${CAMPOS[k]}=${v}`]),
    ...(ext === ".mp3" ? ["-id3v2_version", "3"] : []),
    salida,
  ];
}

let hayFfmpeg: boolean | null = null;
export function ffmpegDisponible(): boolean {
  if (hayFfmpeg === null) hayFfmpeg = spawnSync("ffmpeg", ["-version"], { stdio: "ignore" }).status === 0;
  return hayFfmpeg;
}

export function estado(base = carpetaMusica()): { disponible: boolean; motivo: string; carpeta: string } {
  const e = (motivo: string) => ({ disponible: false, motivo, carpeta: base });
  if (!existsSync(base)) return e("La carpeta de música no está montada en el contenedor.");
  try { if (readdirSync(base).length === 0) return e("La carpeta de música está vacía (¿no está montada?)."); } catch { return e("No se puede leer la carpeta de música."); }
  try { accessSync(base, constants.W_OK); } catch { return e("La carpeta de música está montada solo para leer o sin permiso de escritura para el usuario del contenedor."); }
  if (!ffmpegDisponible()) return e("Falta ffmpeg en el contenedor.");
  return { disponible: true, motivo: "", carpeta: base };
}

/** Archivo de una canción a partir de la ruta que da Navidrome (relativa a su biblioteca). Nunca sale de la carpeta de música. */
export function resolverRuta(rel: string, base = carpetaMusica()): string | null {
  const raiz = resolve(base);
  const trozos = rel.replace(/\\/g, "/").split("/").filter((t) => t && t !== ".");
  if (trozos.some((t) => t === "..")) return null;
  for (let quitar = 0; quitar <= Math.min(3, trozos.length - 1); quitar++) {
    const p = resolve(raiz, ...trozos.slice(quitar));
    if (!p.startsWith(raiz + sep)) continue;
    try { if (statSync(p).isFile()) return p; } catch { /* siguiente */ }
  }
  return null;
}

interface ItemLote { songId: string; ruta: string; copia: string; titulo: string }
interface Lote { id: string; fecha: number; items: ItemLote[]; deshecho: boolean }

const archivoLote = (id: string) => join(carpetaCopias(), id, "lote.json");
function leerLote(id: string): Lote | null { try { return JSON.parse(readFileSync(archivoLote(id), "utf8")); } catch { return null; } }
const guardarLote = (l: Lote) => writeFileSync(archivoLote(l.id), JSON.stringify(l));

export function listarLotes(): { id: string; fecha: number; canciones: number; deshecho: boolean }[] {
  if (!existsSync(carpetaCopias())) return [];
  return readdirSync(carpetaCopias()).map(leerLote).filter((l): l is Lote => !!l).sort((a, b) => b.fecha - a.fecha)
    .map((l) => ({ id: l.id, fecha: l.fecha, canciones: l.items.length, deshecho: l.deshecho }));
}

function podar() {
  for (const l of listarLotes().slice(LOTES_MAX)) rmSync(join(carpetaCopias(), l.id), { recursive: true, force: true });
}

function ejecutarFfmpeg(args: string[]): Promise<void> {
  return new Promise((ok, mal) => {
    const p = spawn("ffmpeg", args, { stdio: ["ignore", "ignore", "pipe"] });
    let err = "";
    p.stderr.on("data", (d) => { err = (err + d).slice(-600); });
    p.on("error", mal);
    p.on("close", (c) => (c === 0 ? ok() : mal(new Error(err.trim() || `ffmpeg terminó con código ${c}`))));
  });
}

/** Cambia el archivo por una copia nueva sin dejar a medias el original. */
function sustituir(destino: string, origen: string) {
  const tmp = join(dirname(destino), `.mementos-${randomBytes(4).toString("hex")}${extname(destino)}`);
  try {
    copyFileSync(origen, tmp);
    try { chmodSync(tmp, statSync(destino).mode); } catch { /* ignora */ }
    renameSync(tmp, destino);
  } catch (e) { rmSync(tmp, { force: true }); throw e; }
}

let turno: Promise<unknown> = Promise.resolve();
const enFila = <T>(f: () => Promise<T>): Promise<T> => { const p = turno.then(f, f); turno = p.catch(() => {}); return p; };

async function escanear() { try { await subsonicJson("startScan"); } catch { /* si no puede, Navidrome lo verá en su próximo escaneo */ } }

export interface CambioCancion { id: string; campos: Record<string, unknown> }
export interface ResultadoLote { lote: string | null; cambiadas: number; errores: { id: string; error: string }[] }

/** Aplica los cambios canción a canción, con copia previa de cada archivo. */
export function aplicar(cambios: CambioCancion[], base = carpetaMusica(), rutaDe?: (id: string) => Promise<string>): Promise<ResultadoLote> {
  return enFila(async () => {
    const est = estado(base);
    if (!est.disponible) throw new Error(est.motivo);
    if (!Array.isArray(cambios) || cambios.length === 0 || cambios.length > 500) throw new Error("Entre 1 y 500 canciones");
    const lote: Lote = { id: `${Date.now()}-${randomBytes(3).toString("hex")}`, fecha: Date.now(), items: [], deshecho: false };
    mkdirSync(join(carpetaCopias(), lote.id), { recursive: true });
    const errores: { id: string; error: string }[] = [];
    const rutaSub = rutaDe ?? (async (id: string) => String((await subsonicJson("getSong", { id })).song?.path ?? ""));
    for (const c of cambios) {
      try {
        const campos = validarCampos(c.campos);
        const rel = await rutaSub(String(c.id));
        const ruta = rel ? resolverRuta(rel, base) : null;
        if (!ruta) throw new Error("No encuentro el archivo en la carpeta de música");
        const copia = join(carpetaCopias(), lote.id, `${lote.items.length}${extname(ruta)}.bak`);
        copyFileSync(ruta, copia);
        const tmp = join(dirname(ruta), `.mementos-${randomBytes(4).toString("hex")}${extname(ruta)}`);
        try {
          await ejecutarFfmpeg(argsFfmpeg(ruta, tmp, campos));
          try { chmodSync(tmp, statSync(ruta).mode); } catch { /* ignora */ }
          renameSync(tmp, ruta);
        } catch (e) { rmSync(tmp, { force: true }); rmSync(copia, { force: true }); throw e; }
        lote.items.push({ songId: String(c.id), ruta, copia, titulo: basename(ruta) });
      } catch (e) { errores.push({ id: String(c.id), error: (e as Error).message }); }
    }
    if (lote.items.length === 0) { rmSync(join(carpetaCopias(), lote.id), { recursive: true, force: true }); return { lote: null, cambiadas: 0, errores }; }
    guardarLote(lote);
    podar();
    await escanear();
    return { lote: lote.id, cambiadas: lote.items.length, errores };
  });
}

/** Devuelve los archivos de un lote a como estaban antes. */
export function deshacer(id: string): Promise<{ restauradas: number; errores: string[] }> {
  return enFila(async () => {
    if (!/^[\w-]{1,60}$/.test(id)) throw new Error("Lote no válido");
    const l = leerLote(id);
    if (!l) throw new Error("No existe ese lote");
    if (l.deshecho) throw new Error("Ese lote ya está deshecho");
    let restauradas = 0; const errores: string[] = [];
    for (const it of l.items) {
      try { sustituir(it.ruta, it.copia); restauradas++; } catch (e) { errores.push(`${it.titulo}: ${(e as Error).message}`); }
    }
    if (errores.length === 0) { l.deshecho = true; guardarLote(l); }
    await escanear();
    return { restauradas, errores };
  });
}
