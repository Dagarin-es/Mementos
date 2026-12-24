// Sincronización con la app. Fusión a tres bandas: lo que manda la app, lo que hay aquí y lo que quedó en la última
// sincronización con ese dispositivo (la «base»). Lo que solo cambió en un lado se copia al otro (también los borrados);
// si cambió en los dos, gana el cambio más reciente. La primera vez no hay base: se une todo y, si chocan, manda la app.
import { db, tx } from "./db.js";
import * as store from "./store.js";
import { quitarRepetidas } from "./spotify.js";

export interface Pod { feed: string; title?: string; inNews?: boolean }
export interface Lista { nombre: string; feeds: string[] }
export interface Ep { feed: string; guid: string; pos?: number; played?: boolean; liked?: boolean; isNew?: boolean; listenedAt?: number; nota?: number; cambiado?: number }
export interface Ficha {
  tipo: string; tmdbId?: number; titulo: string; anio?: number; poster?: string | null; sinopsis?: string; estado?: string; nota?: number; comentario?: string;
  vistoEn?: number; eps?: string[]; totalEps?: number; liked?: boolean; estreno?: string; epsFechas?: Record<string, number>; revistas?: number[];
  autor?: string; extId?: string; cambiado?: number;
}
export interface Escucha { feed: string; guid: string; day: string; ms: number }
export interface Terminado { feed: string; guid: string; at: number }
export interface Cancion { id: string; title?: string; artist?: string; album?: string; at: number }
export interface Nota { id: string; nota: number; title?: string; artist?: string; album?: string }
export interface Estado {
  podcasts: Pod[]; listas: Lista[]; episodios: Ep[]; diario: Ficha[]; escucha: Escucha[];
  terminados: Terminado[]; musicaEscuchas: Cancion[]; musicaNotas: Nota[];
}
/** Lo que un lado no ha podido aplicar (un feed que no responde, un episodio que no tiene): no cuenta como borrado. */
export interface Desconocidos { podcasts?: string[]; episodios?: string[] }

export const vacio = (): Estado => ({ podcasts: [], listas: [], episodios: [], diario: [], escucha: [], terminados: [], musicaEscuchas: [], musicaNotas: [] });

export const claveEp = (e: { feed: string; guid: string }) => `${e.feed}\u0001${e.guid}`;
export const claveFicha = (f: Ficha) =>
  (f.tmdbId ?? 0) > 0 ? `${f.tipo}:${f.tmdbId}`
    : `${f.tipo}:${f.titulo.trim().toLowerCase()}|${(f.autor ?? "").trim().toLowerCase()}|${f.tipo === "book" ? "" : f.anio ?? 0}`;

const mapa = <T>(l: T[] | undefined, k: (t: T) => string) => new Map((l ?? []).map((x) => [k(x), x]));
const igual = (a: unknown, b: unknown) => JSON.stringify(a) === JSON.stringify(b);
const nada = (v: unknown) => v === undefined || v === null || v === 0 || v === "" || v === false;

/** Un campo: el que ha cambiado respecto a la base; si los dos, el más reciente. Sin base manda la app, salvo que no tenga nada. */
function campo<T>(b: T | undefined, a: T, s: T, hayBase: boolean, gana: "app" | "srv"): T {
  if (igual(a, s)) return a;
  if (!hayBase) return nada(a) ? s : nada(s) ? a : gana === "app" ? a : s;
  if (igual(a, b)) return s;
  if (igual(s, b)) return a;
  return gana === "app" ? a : s;
}

/** Conjuntos: lo añadido en cualquiera de los dos se queda; lo quitado en cualquiera (estaba en la base) se va. */
function conjunto<T>(b: T[] | undefined, a: T[], s: T[]): T[] {
  const bs = new Set(b ?? []), as = new Set(a), ss = new Set(s);
  return [...new Set([...a, ...s])].filter((x) => (as.has(x) && ss.has(x)) || !bs.has(x));
}

const ganador = (a?: { cambiado?: number }, s?: { cambiado?: number }, primera = false): "app" | "srv" =>
  primera || (a?.cambiado ?? 0) >= (s?.cambiado ?? 0) ? "app" : "srv";

export function fusionar(base: Estado | null, app: Estado, srv: Estado): Estado {
  const b = base ?? vacio();
  const r = vacio();

  // Podcasts
  const bp = mapa(b.podcasts, (p) => p.feed), ap = mapa(app.podcasts, (p) => p.feed), sp = mapa(srv.podcasts, (p) => p.feed);
  for (const feed of conjunto([...bp.keys()], [...ap.keys()], [...sp.keys()])) {
    const a = ap.get(feed), s = sp.get(feed), v = bp.get(feed);
    const inNews = a && s ? campo(v?.inNews, a.inNews !== false, s.inNews !== false, !!v, "app") : (a ?? s)!.inNews !== false;
    r.podcasts.push({ feed, title: a?.title ?? s?.title, inNews });
  }
  const sigo = new Set(r.podcasts.map((p) => p.feed));

  // Listas (por nombre)
  const bl = mapa(b.listas, (l) => l.nombre), al = mapa(app.listas, (l) => l.nombre), sl = mapa(srv.listas, (l) => l.nombre);
  for (const nombre of conjunto([...bl.keys()], [...al.keys()], [...sl.keys()])) {
    const a = al.get(nombre), s = sl.get(nombre), v = bl.get(nombre);
    const feeds = a && s ? conjunto(v?.feeds, a.feeds, s.feeds) : (a ?? s)!.feeds;
    r.listas.push({ nombre, feeds: feeds.filter((f) => sigo.has(f)).sort() });
  }

  // Estado de cada episodio (no estar = sin nada: sin posición, sin escuchar…)
  const be = mapa(b.episodios, claveEp), ae = mapa(app.episodios, claveEp), se = mapa(srv.episodios, claveEp);
  for (const k of new Set([...be.keys(), ...ae.keys(), ...se.keys()])) {
    const v = be.get(k), a = ae.get(k), s = se.get(k);
    const ref = a ?? s ?? v!;
    if (!sigo.has(ref.feed)) continue;
    const gana = ganador(a, s, !base);
    const n = <K extends "pos" | "listenedAt" | "nota">(c: K) => campo(v ? v[c] ?? 0 : undefined, a?.[c] ?? 0, s?.[c] ?? 0, !!v, gana);
    const f = <K extends "played" | "liked" | "isNew">(c: K) => campo(v ? !!v[c] : undefined, !!a?.[c], !!s?.[c], !!v, gana);
    const e: Ep = { feed: ref.feed, guid: ref.guid, pos: n("pos"), played: f("played"), liked: f("liked"), isNew: f("isNew"), listenedAt: n("listenedAt"), nota: n("nota"),
      cambiado: Math.max(a?.cambiado ?? 0, s?.cambiado ?? 0) };
    // «isNew» es el único que un lado puede tener por haber actualizado antes el feed: si ya está escuchado, no es nuevo
    if (e.played) e.isNew = false;
    if (e.pos || e.played || e.liked || e.isNew || e.listenedAt || e.nota) r.episodios.push(e);
  }

  // Diario (series, películas, libros)
  const bd = mapa(b.diario, claveFicha), ad = mapa(app.diario, claveFicha), sd = mapa(srv.diario, claveFicha);
  const sinMarca = (f: Ficha) => JSON.stringify(normal({ ...f, cambiado: 0, poster: null, sinopsis: "" }));
  for (const k of new Set([...bd.keys(), ...ad.keys(), ...sd.keys()])) {
    const v = bd.get(k), a = ad.get(k), s = sd.get(k);
    if (!a && !s) continue;
    if (!a || !s) {
      const queda = (a ?? s)!;
      // Borrado en un lado y sin tocar en el otro: se borra. Si en el otro se ha cambiado, se conserva.
      if (v && sinMarca(v) === sinMarca(queda)) continue;
      r.diario.push(normal(queda));
      continue;
    }
    const x = normal(a), y = normal(s), z = v ? normal(v) : undefined;
    const gana = ganador(a, s, !base);
    const out: Record<string, unknown> = {};
    for (const c of Object.keys(x) as (keyof Ficha)[]) out[c] = campo<unknown>(z?.[c], x[c], y[c], !!z, gana);
    out.eps = conjunto(z?.eps, x.eps!, y.eps!).sort();
    const fechas: Record<string, number> = {};
    for (const ep of out.eps as string[]) {
      const f = campo<number>(z ? z.epsFechas![ep] ?? 0 : undefined, x.epsFechas![ep] ?? 0, y.epsFechas![ep] ?? 0, !!z, gana);
      if (f) fechas[ep] = f;
    }
    out.epsFechas = fechas;
    out.revistas = conjunto(z?.revistas, x.revistas!, y.revistas!).sort((m, n) => m - n);
    out.cambiado = Math.max(a.cambiado ?? 0, s.cambiado ?? 0);
    r.diario.push(out as unknown as Ficha);
  }

  // Tiempo escuchado: se suma lo que ha crecido en cada lado
  const kt = (t: Escucha) => `${t.day}\u0001${claveEp(t)}`;
  const bt = mapa(b.escucha, kt), at = mapa(app.escucha, kt), st = mapa(srv.escucha, kt);
  for (const k of new Set([...at.keys(), ...st.keys(), ...bt.keys()])) {
    const v = bt.get(k), a = at.get(k), s = st.get(k), ref = (a ?? s ?? v)!;
    if (!sigo.has(ref.feed)) continue;
    const am = a?.ms ?? v?.ms ?? 0, sm = s?.ms ?? v?.ms ?? 0;
    const ms = v ? Math.max(0, am + sm - v.ms) : Math.max(am, sm);
    if (ms > 0) r.escucha.push({ feed: ref.feed, guid: ref.guid, day: ref.day, ms });
  }

  // Lo que solo se suma: episodios terminados y cada canción escuchada
  r.terminados = [...mapa([...srv.terminados, ...app.terminados], (t) => `${claveEp(t)}\u0001${t.at}`).values()].filter((t) => sigo.has(t.feed));
  r.musicaEscuchas = [...mapa([...srv.musicaEscuchas, ...app.musicaEscuchas], (m) => `${m.id}\u0001${m.at}`).values()].filter((m) => !m.id.startsWith("sp:"));

  // Notas de canciones
  const bn = mapa(b.musicaNotas, (n) => n.id), an = mapa(app.musicaNotas, (n) => n.id), sn = mapa(srv.musicaNotas, (n) => n.id);
  for (const id of new Set([...bn.keys(), ...an.keys(), ...sn.keys()])) {
    const v = bn.get(id), a = an.get(id), s = sn.get(id);
    const nota = campo(v?.nota, a?.nota ?? 0, s?.nota ?? 0, !!v, "app");
    if (nota > 0) r.musicaNotas.push({ ...(v ?? {}), ...(s ?? {}), ...(a ?? {}), id, nota });
  }
  return r;
}

/** Todos los campos presentes y en el mismo orden, para poder compararlos. */
function normal(f: Ficha): Ficha {
  const fechas = f.epsFechas ?? {};
  return {
    tipo: f.tipo, tmdbId: f.tmdbId ?? 0, titulo: f.titulo, anio: f.anio ?? 0, poster: f.poster || null, sinopsis: f.sinopsis ?? "", estado: f.estado ?? "pendiente",
    nota: f.nota ?? 0, comentario: f.comentario ?? "", vistoEn: f.vistoEn ?? 0, eps: [...(f.eps ?? [])].sort(), totalEps: f.totalEps ?? 0, liked: !!f.liked,
    estreno: f.estreno ?? "", epsFechas: Object.fromEntries(Object.keys(fechas).sort().map((k) => [k, fechas[k]])), revistas: [...(f.revistas ?? [])].sort((m, n) => m - n),
    autor: f.autor ?? "", extId: f.extId ?? "", cambiado: f.cambiado ?? 0,
  };
}

// ---------- Lectura y escritura en la base de datos del servidor ----------
const json = <T>(s: unknown, def: T): T => { try { return JSON.parse(String(s)) as T; } catch { return def; } };

export function leerEstado(): Estado {
  const pods = db.prepare("SELECT id, feed_url, title, in_news FROM podcasts").all() as { id: number; feed_url: string; title: string; in_news: number }[];
  const feedDe = new Map(pods.map((p) => [p.id, p.feed_url]));
  return {
    podcasts: pods.map((p) => ({ feed: p.feed_url, title: p.title, inNews: !!p.in_news })),
    listas: store.lists().map((l) => ({ nombre: l.name, feeds: l.podcasts.map((i) => feedDe.get(i)!).filter(Boolean).sort() })),
    episodios: (db.prepare(`SELECT p.feed_url AS feed, e.guid, e.position_ms, e.played, e.liked, e.is_new, e.listened_at, e.rating, e.updated_at
        FROM episodes e JOIN podcasts p ON p.id = e.podcast_id WHERE e.position_ms > 0 OR e.played = 1 OR e.liked = 1 OR e.is_new = 1 OR e.rating > 0`).all() as Record<string, any>[])
      .map((e) => ({ feed: e.feed, guid: e.guid, pos: e.position_ms, played: !!e.played, liked: !!e.liked, isNew: !!e.is_new, listenedAt: e.listened_at, nota: e.rating, cambiado: e.updated_at })),
    diario: (db.prepare("SELECT * FROM media_items ORDER BY id").all() as Record<string, any>[]).map((m) => ({
      tipo: m.tipo, tmdbId: m.tmdb_id, titulo: m.titulo, anio: m.anio, poster: m.poster, sinopsis: m.sinopsis, estado: m.estado, nota: m.nota, comentario: m.comentario,
      vistoEn: m.visto_en, eps: json<string[]>(m.eps, []), totalEps: m.total_eps, liked: !!m.liked, estreno: m.estreno, epsFechas: json(m.eps_fechas, {}),
      revistas: json<number[]>(m.revistas, []), autor: m.autor ?? "", extId: m.ext_id ?? "", cambiado: m.updated_at,
    })),
    escucha: db.prepare(`SELECT p.feed_url AS feed, e.guid, t.day, t.ms FROM listen_time t JOIN episodes e ON e.id = t.episode_id JOIN podcasts p ON p.id = e.podcast_id`).all() as unknown as Escucha[],
    terminados: db.prepare(`SELECT p.feed_url AS feed, e.guid, c.at FROM completions c JOIN episodes e ON e.id = c.episode_id JOIN podcasts p ON p.id = e.podcast_id`).all() as unknown as Terminado[],
    musicaEscuchas: db.prepare("SELECT song_id AS id, title, artist, album, at FROM music_listens WHERE song_id NOT LIKE 'sp:%' AND song_id NOT LIKE 'nd:%'").all() as unknown as Cancion[],
    musicaNotas: db.prepare("SELECT song_id AS id, rating AS nota, title, artist, album FROM music_ratings WHERE rating > 0").all() as unknown as Nota[],
  };
}

/** Deja el servidor como dice [r] (partiendo de [antes]). Devuelve lo que no se ha podido aplicar. */
export async function aplicar(antes: Estado, r: Estado): Promise<Required<Desconocidos>> {
  const fallos: Required<Desconocidos> = { podcasts: [], episodios: [] };
  const quiero = new Set(r.podcasts.map((p) => p.feed)), habia = new Set(antes.podcasts.map((p) => p.feed));
  await store.pool(r.podcasts.filter((p) => !habia.has(p.feed)), 4, async (p) => {
    try { await store.addPodcast(p.feed); } catch { fallos.podcasts.push(p.feed); }
  });
  tx(() => {
    const idDe = () => new Map((db.prepare("SELECT id, feed_url FROM podcasts").all() as { id: number; feed_url: string }[]).map((p) => [p.feed_url, p.id]));
    for (const [feed, id] of idDe()) if (habia.has(feed) && !quiero.has(feed)) store.deletePodcast(id);
    const ids = idDe();
    for (const p of r.podcasts) { const id = ids.get(p.feed); if (id) db.prepare("UPDATE podcasts SET in_news = ? WHERE id = ?").run(p.inNews === false ? 0 : 1, id); }

    const nombres = new Set(r.listas.map((l) => l.nombre));
    for (const l of store.lists()) if (!nombres.has(l.name)) store.deleteList(l.id);
    for (const l of r.listas) {
      const id = store.lists().find((x) => x.name === l.nombre)?.id ?? store.createList(l.nombre);
      store.setListPodcasts(id, l.feeds.map((f) => ids.get(f)).filter((x): x is number => !!x));
    }

    const epId = (k: { feed: string; guid: string }) => {
      const p = ids.get(k.feed);
      return p ? (db.prepare("SELECT id FROM episodes WHERE podcast_id = ? AND guid = ?").get(p, k.guid) as { id: number } | undefined)?.id : undefined;
    };
    const previos = mapa(antes.episodios, claveEp);
    const nuevos = mapa(r.episodios, claveEp);
    for (const [k, e] of new Map([...previos, ...nuevos])) {
      const x = nuevos.get(k), y = previos.get(k);
      if (x && y && x.pos === y.pos && !!x.played === !!y.played && !!x.liked === !!y.liked && !!x.isNew === !!y.isNew && x.listenedAt === y.listenedAt && x.nota === y.nota) continue;
      const id = epId(e);
      if (!id) { if (x) fallos.episodios.push(k); continue; }
      db.prepare("UPDATE episodes SET position_ms=?, played=?, liked=?, is_new=?, listened_at=?, rating=?, updated_at=? WHERE id=?")
        .run(x?.pos ?? 0, x?.played ? 1 : 0, x?.liked ? 1 : 0, x?.isNew ? 1 : 0, x?.listenedAt ?? 0, x?.nota ?? 0, x?.cambiado || Date.now(), id);
    }

    // Diario
    const filas = db.prepare("SELECT * FROM media_items").all() as Record<string, any>[];
    const idFicha = new Map(filas.map((m) => [claveFicha({ tipo: m.tipo, tmdbId: m.tmdb_id, titulo: m.titulo, anio: m.anio, autor: m.autor }), m.id as number]));
    const quedan = new Set(r.diario.map(claveFicha));
    for (const [k, id] of idFicha) if (!quedan.has(k)) db.prepare("DELETE FROM media_items WHERE id = ?").run(id);
    for (const f of r.diario.map(normal)) {
      const v = [f.tipo, f.tmdbId!, f.titulo, f.anio!, f.poster ?? null, f.sinopsis!, f.estado!, f.nota!, f.comentario!, f.vistoEn!, JSON.stringify(f.eps), f.totalEps!,
        f.liked ? 1 : 0, f.estreno!, JSON.stringify(f.epsFechas), JSON.stringify(f.revistas), f.autor!, f.extId!, f.cambiado || Date.now()];
      const id = idFicha.get(claveFicha(f));
      if (id) db.prepare(`UPDATE media_items SET tipo=?, tmdb_id=?, titulo=?, anio=?, poster=?, sinopsis=?, estado=?, nota=?, comentario=?, visto_en=?, eps=?, total_eps=?,
          liked=?, estreno=?, eps_fechas=?, revistas=?, autor=?, ext_id=?, updated_at=? WHERE id=?`).run(...v, id);
      else db.prepare(`INSERT INTO media_items (tipo, tmdb_id, titulo, anio, poster, sinopsis, estado, nota, comentario, visto_en, eps, total_eps,
          liked, estreno, eps_fechas, revistas, autor, ext_id, updated_at, created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)`).run(...v, Date.now());
    }

    for (const t of r.escucha) {
      const id = epId(t);
      if (id) db.prepare(`INSERT INTO listen_time (day, episode_id, podcast_id, ms) SELECT ?, ?, podcast_id, ? FROM episodes WHERE id = ?
        ON CONFLICT (day, episode_id) DO UPDATE SET ms = excluded.ms`).run(t.day, id, t.ms, id);
    }
    for (const t of r.terminados) {
      const id = epId(t);
      if (id && !db.prepare("SELECT 1 FROM completions WHERE episode_id = ? AND at = ?").get(id, t.at))
        db.prepare("INSERT INTO completions (episode_id, podcast_id, at) SELECT id, podcast_id, ? FROM episodes WHERE id = ?").run(t.at, id);
    }
    const oidas = new Set(antes.musicaEscuchas.map((m) => `${m.id}\u0001${m.at}`));
    for (const m of r.musicaEscuchas) if (!oidas.has(`${m.id}\u0001${m.at}`))
      db.prepare("INSERT INTO music_listens (song_id, title, artist, album, at) VALUES (?, ?, ?, ?, ?)").run(m.id, m.title ?? "", m.artist ?? "", m.album ?? "", m.at);
    const conNota = new Set(r.musicaNotas.map((n) => n.id));
    for (const n of antes.musicaNotas) if (!conNota.has(n.id)) db.prepare("DELETE FROM music_ratings WHERE song_id = ?").run(n.id);
    for (const n of r.musicaNotas) db.prepare(`INSERT INTO music_ratings (song_id, rating, title, artist, album, updated_at) VALUES (?, ?, ?, ?, ?, ?)
      ON CONFLICT (song_id) DO UPDATE SET rating = excluded.rating`).run(n.id, n.nota, n.title ?? "", n.artist ?? "", n.album ?? "", Date.now());
  });
  quitarRepetidas();
  return fallos;
}

/** Quita de la base lo que no llegó a aplicarse, para que la próxima vez se vuelva a intentar en lugar de tomarse por un borrado. */
export function sinDesconocidos(b: Estado, d: Desconocidos): Estado {
  const pods = new Set(d.podcasts ?? []), eps = new Set(d.episodios ?? []);
  if (!pods.size && !eps.size) return b;
  const fuera = (x: { feed: string; guid: string }) => pods.has(x.feed) || eps.has(claveEp(x));
  return {
    ...b,
    podcasts: b.podcasts.filter((p) => !pods.has(p.feed)),
    listas: b.listas.map((l) => ({ ...l, feeds: l.feeds.filter((f) => !pods.has(f)) })),
    episodios: b.episodios.filter((e) => !fuera(e)),
    escucha: b.escucha.filter((e) => !fuera(e)),
  };
}

const limpio = (e: Partial<Estado> | undefined): Estado => {
  const v = vacio();
  for (const k of Object.keys(v) as (keyof Estado)[]) if (Array.isArray(e?.[k])) (v[k] as unknown[]) = (e![k] as unknown[]).filter((x) => x && typeof x === "object");
  return v;
};

let cola: Promise<unknown> = Promise.resolve();

export interface Peticion { dispositivo: string; rev?: number; desconocidos?: Desconocidos; estado: Partial<Estado> }

/** Una sincronización (de una en una). Devuelve cómo tiene que quedar la app y el número de revisión que debe guardar. */
export function sincronizar(p: Peticion): Promise<{ rev: number; primera: boolean; estado: Estado; sinAplicar: Desconocidos }> {
  const paso = cola.then(async () => {
    const disp = String(p.dispositivo ?? "").slice(0, 80);
    if (!disp) throw new Error("Falta el identificador del dispositivo");
    const app = limpio(p.estado);
    for (const m of app.diario) if (m.poster?.startsWith("file:")) m.poster = null; // rutas del móvil: aquí no se ven
    const fila = p.rev ? db.prepare("SELECT json FROM sync_bases WHERE device = ? AND rev = ?").get(disp, p.rev) as { json: string } | undefined : undefined;
    let base = fila ? sinDesconocidos(JSON.parse(fila.json) as Estado, p.desconocidos ?? {}) : null;
    // Una app «vacía» que antes tenía cosas es un móvil recién instalado, no alguien que lo ha borrado todo
    if (base && base.podcasts.length > 3 && app.podcasts.length === 0 && app.diario.length === 0) base = null;
    const antes = leerEstado();
    // Portadas guardadas con la ruta del móvil (0.26): se quitan para que entre la buena
    for (const m of antes.diario) if (m.poster?.startsWith("file:")) m.poster = null;
    if (base) for (const m of base.diario) if (m.poster?.startsWith("file:")) m.poster = null;
    const r = fusionar(base, app, antes);
    const sinAplicar = await aplicar(antes, r);
    const rev = Date.now();
    const guardar = sinDesconocidos(r, sinAplicar);
    tx(() => {
      db.prepare("INSERT INTO sync_bases (device, rev, json) VALUES (?, ?, ?)").run(disp, rev, JSON.stringify(guardar));
      // Se guardan las dos últimas: si la app no llega a recibir la respuesta, repite con la anterior
      db.prepare("DELETE FROM sync_bases WHERE device = ? AND rev NOT IN (SELECT rev FROM sync_bases WHERE device = ? ORDER BY rev DESC LIMIT 2)").run(disp, disp);
    });
    return { rev, primera: !base, estado: r, sinAplicar };
  });
  cola = paso.catch(() => {});
  return paso;
}
