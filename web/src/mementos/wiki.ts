// Anécdotas de la Wikipedia en castellano. Sin IA: se busca el artículo de lo que has visto, leído o escuchado y se elige,
// tal cual está escrita, la frase que más pinta de anécdota tiene. Se guarda para no preguntar dos veces.
import type { Arte, Curiosidad, Resumen, Top } from "./calculo";

export type TipoWiki = "pelicula" | "serie" | "libro" | "artista";
const PISTA: Record<TipoWiki, string> = { pelicula: "película", serie: "serie de televisión", libro: "novela", artista: "banda cantante" };
const ES_DE: Record<TipoWiki, RegExp> = {
  pelicula: /pel[ií]cula|largometraje|filme/i, serie: /serie|miniserie/i, libro: /novela|libro|obra|ensayo|saga/i,
  artista: /banda|grupo|cantante|m[úu]sico|compositor|rapero|cantautor|d[úu]o|disc[ij]/i,
};

const llano = (s: string) => s.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase().replace(/\([^)]*\)\s*$/, "").replace(/[^a-z0-9ñ]+/g, " ").trim();
/** El artículo vale si se titula como lo que buscamos y la entradilla dice que es de ese tipo. */
export const valeArticulo = (nombre: string, tipo: TipoWiki, titulo: string, texto: string) => llano(titulo) === llano(nombre) && ES_DE[tipo].test(texto.slice(0, 400));

const SEÑALES: [RegExp, number][] = [
  [/r[eé]cord|por primera vez|la primera (pel|serie|novela|obra|banda|vez|mujer)/i, 5], [/iba a|originalmente|en un principio|rechaz|censur|prohib/i, 5],
  [/basad[ao] en hechos|inspirad[ao] en|se rod[oó]|rodaje|escribi[oó] .* (mientras|durante)/i, 4], [/óscar|goya|emmy|grammy|globo de oro|premio planeta|nobel|palma de oro/i, 3],
  [/millones de (copias|ejemplares|discos|espectadores)|traducid[ao] a/i, 3], [/premio|galard|nominad/i, 1],
];
/** La frase con más pinta de anécdota; `null` si ninguna lo parece. */
export function elegirFrase(texto: string): string | null {
  const frases = texto.split("\n").filter((l) => l && !l.startsWith("=")).join(" ").split(/(?<=[.!?])\s+(?=[A-ZÁÉÍÓÚÑ¿¡«"])/);
  let mejor: string | null = null, max = 0;
  for (const f of frases.slice(0, 250)) {
    const s = f.replace(/\[\d+\]|​/g, "").replace(/\s+/g, " ").trim();
    if (s.length < 70 || s.length > 260 || /^(sin embargo|además|esto|este|esta|ello|dicho|por ello|así|también|tambi[eé]n)\b/i.test(s)) continue;
    const p = SEÑALES.reduce((a, [re, n]) => (re.test(s) ? a + n : a), 0);
    if (p > max) { max = p; mejor = s; }
  }
  return mejor;
}

const CLAVE = "mementos-wiki";
const leer = (): Record<string, string> => { try { return JSON.parse(localStorage.getItem(CLAVE) ?? "{}"); } catch { return {}; } };
const apuntar = (k: string, v: string) => { try { localStorage.setItem(CLAVE, JSON.stringify({ ...leer(), [k]: v })); } catch { /* sin almacenamiento */ } };

async function frase(nombre: string, tipo: TipoWiki): Promise<string> {
  const k = `${tipo}:${llano(nombre)}`;
  const ya = leer()[k];
  if (ya !== undefined) return ya;
  // La búsqueda da los candidatos; el texto entero solo se puede pedir de uno en uno
  const q = new URLSearchParams({ action: "query", generator: "search", gsrsearch: `${nombre} ${PISTA[tipo]}`, gsrlimit: "3", format: "json", formatversion: "2", origin: "*" });
  const api = "https://es.wikipedia.org/w/api.php?";
  const r = await (await fetch(api + q, { signal: AbortSignal.timeout(6000) })).json();
  const paginas = ((r.query?.pages ?? []) as { pageid: number; title: string; index: number }[]).sort((a, b) => a.index - b.index).filter((p) => llano(p.title) === llano(nombre));
  let out = "";
  for (const p of paginas.slice(0, 2)) {
    const t = new URLSearchParams({ action: "query", pageids: String(p.pageid), prop: "extracts", explaintext: "1", format: "json", formatversion: "2", origin: "*" });
    const j = await (await fetch(api + t, { signal: AbortSignal.timeout(6000) })).json();
    const texto = String(j.query?.pages?.[0]?.extract ?? "");
    if (valeArticulo(nombre, tipo, p.title, texto)) { out = elegirFrase(texto) ?? ""; break; }
  }
  apuntar(k, out);
  return out;
}

/** Hasta 6 anécdotas de lo que sale en el resumen. Si no hay red, ninguna. */
export async function anecdotas(r: Resumen): Promise<Curiosidad[]> {
  const pide = (l: Top[], tipo: TipoWiki, arte: Arte, n: number) => l.slice(0, n).map((x) => ({ x, tipo, arte }));
  const lista = [...pide(r.pelisVistas, "pelicula", "planeta", 4), ...pide(r.topSeries, "serie", "silo", 3), ...pide(r.librosLeidos, "libro", "libro", 3), ...pide(r.topArtistas, "artista", "disco", 3)];
  const res = await Promise.all(lista.map(async ({ x, tipo, arte }) => {
    const texto = await frase(x.nombre, tipo).catch(() => "");
    return texto ? { titulo: x.nombre, texto, fuente: "Wikipedia", imagen: x.imagen, arte, tono: x.tono } : null;
  }));
  return res.filter((c): c is Curiosidad => !!c).slice(0, 6);
}
