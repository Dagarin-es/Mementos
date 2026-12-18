// Búsqueda de podcasts por título en índices públicos sin clave: Apple Podcasts (iTunes Search) y fyyd.
import { APP_VERSION } from "./net.js";

export interface Hallazgo { title: string; author: string | null; feedUrl: string; imageUrl: string | null; fuente: string }

type Json = Record<string, unknown>;
const txt = (v: unknown) => (typeof v === "string" && v.trim() ? v.trim() : null);

export function parseApple(json: unknown): Hallazgo[] {
  const res = (json as Json | null)?.results;
  if (!Array.isArray(res)) return [];
  const out: Hallazgo[] = [];
  for (const o of res as Json[]) {
    const feedUrl = txt(o.feedUrl);
    const title = txt(o.collectionName) ?? txt(o.trackName);
    if (feedUrl && title) out.push({ title, author: txt(o.artistName), feedUrl, imageUrl: txt(o.artworkUrl600) ?? txt(o.artworkUrl100), fuente: "Apple Podcasts" });
  }
  return out;
}

export function parseFyyd(json: unknown): Hallazgo[] {
  const res = (json as Json | null)?.data;
  if (!Array.isArray(res)) return [];
  const out: Hallazgo[] = [];
  for (const o of res as Json[]) {
    const feedUrl = txt(o.xmlURL) ?? txt(o.xmlurl);
    const title = txt(o.title);
    if (feedUrl && title) out.push({ title, author: txt(o.author), feedUrl, imageUrl: txt(o.smallImageURL) ?? txt(o.imgURL), fuente: "fyyd" });
  }
  return out;
}

const clave = (u: string) => u.trim().toLowerCase().replace(/^https?:\/\//, "").replace(/^www\./, "").replace(/\/+$/, "");

/** Alterna los resultados de cada índice y quita los repetidos por dirección de feed. */
export function juntar(listas: Hallazgo[][], max = 40): Hallazgo[] {
  const vistos = new Set<string>();
  const out: Hallazgo[] = [];
  for (let i = 0; out.length < max && listas.some((l) => i < l.length); i++) {
    for (const l of listas) {
      const h = l[i];
      if (h && !vistos.has(clave(h.feedUrl))) { vistos.add(clave(h.feedUrl)); out.push(h); }
    }
  }
  return out.slice(0, max);
}

async function pedir(url: URL, leer: (j: unknown) => Hallazgo[]): Promise<Hallazgo[]> {
  const res = await fetch(url, {
    signal: AbortSignal.timeout(12_000),
    headers: { "User-Agent": `Mementos/${APP_VERSION} (podcast)`, Accept: "application/json" },
  });
  if (!res.ok) throw new Error(`${url.hostname} respondió ${res.status}`);
  return leer(await res.json());
}

export async function buscar(texto: string): Promise<Hallazgo[]> {
  const q = texto.trim();
  const apple = new URL("https://itunes.apple.com/search");
  for (const [k, v] of Object.entries({ media: "podcast", entity: "podcast", limit: "25", country: "ES", term: q })) apple.searchParams.set(k, v);
  const fyyd = new URL("https://api.fyyd.de/0.2/search/podcast");
  fyyd.searchParams.set("title", q);
  fyyd.searchParams.set("count", "25");
  const r = await Promise.allSettled([pedir(apple, parseApple), pedir(fyyd, parseFyyd)]);
  if (r.every((x) => x.status === "rejected")) throw new Error((r[0] as PromiseRejectedResult).reason?.message ?? "No se pudo buscar");
  return juntar(r.map((x) => (x.status === "fulfilled" ? x.value : [])));
}
