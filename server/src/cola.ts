// La cola de podcasts que comparten el móvil y la web: lo cargado y lo que viene, en orden. Gana el último cambio.
// El punto de cada episodio no va aquí: ya viaja con la sincronización y con el progreso.
import { db } from "./db.js";
import * as store from "./store.js";

export interface Item { feed: string; guid: string }
export interface Cola { at: number; items: Item[] }

export function leer(): Cola {
  const f = db.prepare("SELECT json FROM extra WHERE clave = 'cola'").get() as { json: string } | undefined;
  try { return f ? (JSON.parse(f.json) as Cola) : { at: 0, items: [] }; } catch { return { at: 0, items: [] }; }
}

const idDe = (i: Item) => (db.prepare("SELECT e.id FROM episodes e JOIN podcasts p ON p.id = e.podcast_id WHERE p.feed_url = ? AND e.guid = ?").get(i.feed, i.guid) as { id: number } | undefined)?.id;
const itemDe = (id: number) => db.prepare("SELECT p.feed_url AS feed, e.guid FROM episodes e JOIN podcasts p ON p.id = e.podcast_id WHERE e.id = ?").get(id) as unknown as Item | undefined;

/** Lo que llega: cuándo cambió allí y sus elementos (la app por feed y guid; la web por id). Si es más reciente, se queda. */
export function poner(cuerpo: { at?: unknown; items?: unknown }) {
  const items = (Array.isArray(cuerpo.items) ? cuerpo.items : []).slice(0, 500)
    .map((x: any) => (typeof x?.id === "number" ? itemDe(x.id) : typeof x?.feed === "string" && typeof x?.guid === "string" ? { feed: x.feed, guid: x.guid } : undefined))
    .filter((x): x is Item => !!x);
  // Un reloj adelantado no puede quedarse ganando para siempre
  const at = Math.min(Number(cuerpo.at) || 0, Date.now() + 60_000);
  let cola = leer();
  if (at > cola.at) {
    cola = { at, items: items.map((i) => ({ feed: i.feed, guid: i.guid })) };
    db.prepare("INSERT INTO extra (clave, json, at) VALUES ('cola', ?, ?) ON CONFLICT(clave) DO UPDATE SET json = excluded.json, at = excluded.at").run(JSON.stringify(cola), at);
  }
  return { ...cola, episodios: cola.items.map(idDe).filter((x): x is number => !!x).map((id) => store.getEpisode(id)) };
}

// La cola de música va aparte: las canciones viajan con su ficha (así la web y el móvil no tienen que preguntar una a una
// al servidor de música), con cuál suena y por qué punto va. También gana el último cambio.
export interface CancionCola { id: string; titulo: string; artista: string; album: string; albumId: string | null; pista: number; anio: number; segundos: number; caratula: string | null }
export interface ColaMusica { at: number; canciones: CancionCola[]; idx: number; pos: number }

export function leerMusica(): ColaMusica {
  const f = db.prepare("SELECT json FROM extra WHERE clave = 'cola_musica'").get() as { json: string } | undefined;
  try { return f ? (JSON.parse(f.json) as ColaMusica) : { at: 0, canciones: [], idx: 0, pos: 0 }; } catch { return { at: 0, canciones: [], idx: 0, pos: 0 }; }
}

const texto = (v: unknown) => (typeof v === "string" ? v.slice(0, 300) : "");
const numero = (v: unknown) => Math.max(0, Math.round(Number(v) || 0));

export function ponerMusica(cuerpo: { at?: unknown; canciones?: unknown; idx?: unknown; pos?: unknown }): ColaMusica {
  const canciones = (Array.isArray(cuerpo.canciones) ? cuerpo.canciones : []).slice(0, 500)
    .filter((c: any) => typeof c?.id === "string" && c.id && c.id.length <= 200)
    .map((c: any): CancionCola => ({ id: c.id, titulo: texto(c.titulo), artista: texto(c.artista), album: texto(c.album), albumId: texto(c.albumId) || null,
      pista: numero(c.pista), anio: numero(c.anio), segundos: numero(c.segundos), caratula: texto(c.caratula) || null }));
  const at = Math.min(Number(cuerpo.at) || 0, Date.now() + 60_000);
  const antes = leerMusica();
  if (at <= antes.at) return antes;
  const cola = { at, canciones, idx: Math.min(numero(cuerpo.idx), Math.max(0, canciones.length - 1)), pos: numero(cuerpo.pos) };
  db.prepare("INSERT INTO extra (clave, json, at) VALUES ('cola_musica', ?, ?) ON CONFLICT(clave) DO UPDATE SET json = excluded.json, at = excluded.at").run(JSON.stringify(cola), at);
  return cola;
}
