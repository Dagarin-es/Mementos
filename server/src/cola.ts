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
