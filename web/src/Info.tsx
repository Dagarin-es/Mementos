// Ventanas de información (Tags 2.0 y datos del feed) y de subtítulos (transcripción) de un podcast o episodio.
import { Fragment, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { api, duracion, fecha, type Cancion, type Chapter, type Letra, type Etiqueta, type InfoEpisodio, type InfoPodcast, type LineaTranscripcion, type Tags2 } from "./api";
import { Cover, Modal } from "./ui";
import { notaAplicada, seek, usePlayer } from "./player";
import { Estrellas, notaTxt } from "./notas";

const leer = (json: string | null | undefined): Tags2 => {
  try {
    const o = JSON.parse(json ?? "{}") as Partial<Tags2>;
    return { tags: Array.isArray(o.tags) ? o.tags : [], info: o.info ?? {} };
  } catch { return { tags: [], info: {} }; }
};

/** Texto con las direcciones web pulsables (se abren en otra pestaña). */
/** Enlaces de las notas: [texto](dirección), direcciones sueltas, «www.» y correos. */
const ENLACE = /(\[[^\]\n]+\]\((?:https?:\/\/|mailto:)[^\s)]+\)|https?:\/\/[^\s<>"')\]]+[^\s<>"')\].,;:!?]|\bwww\.[^\s<>"')\]]+[^\s<>"')\].,;:!?]|[\w.+-]+@[\w-]+(?:\.[\w-]+)+)/g;
/** Notas guardadas antes de la 0.39: quita las etiquetas que se quedaron a la vista y los restos largos de atributos. */
const RESTOS = /<\/?(?:a|b|i|u|p|br|hr|em|ul|ol|li|div|img|pre|sub|sup|font|span|table|tbody|tr|td|th|small|strong|figure|iframe|blockquote|h[1-6])(?![\w-])(?:"[^"]*"|'[^']*'|[^"'<>])*>|<!--[\s\S]*?-->/gi;
/** Una etiqueta que el feed dejó cortada al final de las notas. */
const CORTADA = /<\/?[a-z][a-z0-9]{0,11}(?:\s+[a-z-]+\s*=[^<>]*)?$|<\/?$/i;
export const limpiarNotas = (t: string) => t.replace(RESTOS, "").trimEnd().replace(CORTADA, "").trimEnd();
/** El mismo texto sin las direcciones ocultas, para los resúmenes cortos. */
export const sinEnlaces = (t: string) => limpiarNotas(t).replace(/\[([^\]\n]+)\]\((?:https?:\/\/|mailto:)[^\s)]+\)/g, "$1");
export function Enlazado({ texto }: { texto: string }) {
  return <>{limpiarNotas(texto).split(ENLACE).map((p, i) => {
    if (!(i % 2)) return <Fragment key={i}>{p}</Fragment>;
    const md = p.match(/^\[(.+)\]\((.+)\)$/);
    const url = md ? md[2] : p.startsWith("http") ? p : p.startsWith("www.") ? `https://${p}` : `mailto:${p}`;
    return <a key={i} href={url} target="_blank" rel="noopener noreferrer" onClick={(e) => e.stopPropagation()}>{md ? md[1] : p}</a>;
  })}</>;
}

interface Fila { etiqueta: string; valor: string; url?: string | null; img?: string | null }
const a = (t: Etiqueta, k: string) => (t.attrs[k]?.trim() ? t.attrs[k] : undefined);
const junta = (...v: (string | undefined | false | null)[]) => v.filter(Boolean).join(" · ");

/** Una etiqueta `podcast:` como una fila legible. Las desconocidas salen tal cual, para no perder nada. */
function describir(t: Etiqueta): Fila {
  const txt = t.text.trim();
  switch (t.name.toLowerCase()) {
    case "person": return { etiqueta: "Persona", valor: junta(txt, a(t, "role"), a(t, "group") !== "cast" && a(t, "group")), url: a(t, "href"), img: a(t, "img") };
    case "season": return { etiqueta: "Temporada", valor: junta(txt, a(t, "name")) };
    case "episode": return { etiqueta: "Episodio", valor: junta(txt, a(t, "display")) };
    case "location": return { etiqueta: "Ubicación", valor: junta(txt, a(t, "geo")) };
    case "license": return { etiqueta: "Licencia", valor: txt, url: a(t, "url") };
    case "funding": return { etiqueta: "Apoyar", valor: txt || a(t, "url") || "", url: a(t, "url") };
    case "trailer": return { etiqueta: "Tráiler", valor: txt, url: a(t, "url") };
    case "soundbite": return { etiqueta: "Fragmento", valor: junta(txt, a(t, "startTime") && `desde ${a(t, "startTime")}s`, a(t, "duration") && `${a(t, "duration")}s`) };
    case "transcript": return { etiqueta: "Transcripción", valor: junta(a(t, "type"), a(t, "language"), a(t, "rel")), url: a(t, "url") };
    case "chapters": return { etiqueta: "Capítulos", valor: a(t, "type") ?? "", url: a(t, "url") };
    case "medium": return { etiqueta: "Tipo de medio", valor: txt };
    case "locked": return { etiqueta: "Bloqueado", valor: junta(txt, a(t, "owner") && `dueño: ${a(t, "owner")}`) };
    case "guid": return { etiqueta: "Identificador del podcast", valor: txt };
    case "value": return { etiqueta: "Valor por valor", valor: junta(a(t, "type"), a(t, "method"), `${t.children.filter((c) => c.name === "valueRecipient").length} destinatarios`) };
    case "images": return { etiqueta: "Imágenes", valor: (a(t, "srcset") ?? "").slice(0, 160) };
    case "txt": return { etiqueta: `Nota${a(t, "purpose") ? ` (${a(t, "purpose")})` : ""}`, valor: txt };
    case "updatefrequency": return { etiqueta: "Frecuencia", valor: junta(txt, a(t, "rrule"), a(t, "complete") === "true" && "terminado") };
    case "socialinteract": return { etiqueta: `Comentarios (${a(t, "protocol") ?? "social"})`, valor: a(t, "accountId") ?? a(t, "uri") ?? "", url: a(t, "uri") };
    case "podroll": return { etiqueta: "Recomienda", valor: t.children.map((c) => a(c, "title") ?? a(c, "feedTitle") ?? a(c, "feedGuid") ?? "").join(", ") };
    case "publisher": return { etiqueta: "Editor", valor: t.children.map((c) => a(c, "title") ?? a(c, "feedGuid") ?? "").join(", ") };
    case "chat": return { etiqueta: "Chat", valor: a(t, "server") ?? txt, url: a(t, "url") };
    case "alternateenclosure": return { etiqueta: "Versión alternativa", valor: junta(a(t, "type"), a(t, "title")), url: t.children.find((c) => c.name === "source")?.attrs.uri };
    case "liveitem": return { etiqueta: "Directo", valor: junta(a(t, "status"), a(t, "start")) };
    case "block": return { etiqueta: "Bloqueado en plataformas", valor: junta(txt, a(t, "id")) };
    default: return { etiqueta: t.name, valor: junta(txt, ...Object.entries(t.attrs).map(([k, v]) => `${k}: ${v}`)) };
  }
}

function FilaUi({ f }: { f: Fila }) {
  return (
    <li className="info-fila">
      {f.img ? <Cover src={f.img} alt={f.valor} size={36} /> : null}
      <div>
        <span className="muted small">{f.etiqueta}</span>
        <div>{f.url ? <a href={f.url} target="_blank" rel="noopener noreferrer">{f.valor || f.url}</a> : <Enlazado texto={f.valor} />}</div>
      </div>
    </li>
  );
}

function Seccion({ titulo, children }: { titulo: string; children: ReactNode }) {
  return <section className="info-sec"><h3>{titulo}</h3>{children}</section>;
}

/** Información del podcast (`episodioId` ausente) o del episodio. «Tags 2.0» arriba, luego lo demás que traiga el feed. */
export function InfoModal({ podcastId, episodioId, onClose }: { podcastId: number; episodioId?: number; onClose: () => void }) {
  const [ep, setEp] = useState<InfoEpisodio | null>(null);
  const [pod, setPod] = useState<InfoPodcast | null>(null);
  const [caps, setCaps] = useState<Chapter[]>([]);
  const [nota, setNota] = useState(0);
  useEffect(() => setNota(ep?.rating ?? 0), [ep]);
  const valorar = (n: number) => {
    if (!episodioId) return;
    const antes = nota;
    setNota(n);
    api.notaEpisodio(episodioId, n).then(() => notaAplicada(episodioId, n), () => setNota(antes));
  };
  useEffect(() => {
    if (episodioId) {
      api.infoEpisodio(episodioId).then(setEp, () => {});
      api.capitulos(episodioId).then(setCaps, () => {});
    } else api.infoPodcast(podcastId).then(setPod, () => {});
  }, [podcastId, episodioId]);

  const pTags = useMemo(() => leer(ep ? ep.podcast_tags : pod?.tags_json), [ep, pod]);
  const eTags = useMemo(() => leer(ep?.tags_json), [ep]);
  const cargado = episodioId ? !!ep : !!pod;
  const titulo = ep?.title ?? pod?.title ?? "";
  const filas = [
    ...(ep ? eTags.tags.map(describir) : []),
    ...pTags.tags.map(describir).map((f) => (ep ? { ...f, etiqueta: `${f.etiqueta} · podcast` } : f)),
  ];
  const datos: Fila[] = [];
  const s = (k: string, v: Fila["valor"] | undefined, url?: string) => { if (v) datos.push({ etiqueta: k, valor: v, url }); };
  const ei = eTags.info, pi = pTags.info;
  const txt = (v: string | string[] | undefined) => (Array.isArray(v) ? v.join(", ") : v);
  if (ep) {
    if (ep.pub_date) s("Publicado", fecha(ep.pub_date));
    if (ep.duration_sec) s("Duración", duracion(ep.duration_sec));
    if (ep.played && ep.listened_at) s("Escuchado el", fecha(ep.listened_at));
    s("Temporada (iTunes)", txt(ei.season)); s("Número (iTunes)", txt(ei.episode)); s("Tipo de episodio", txt(ei.episodeType));
    if (ei.enclosureType) s("Formato de audio", junta(txt(ei.enclosureType), ei.enclosureLength && Number(ei.enclosureLength) > 0 ? `${(Number(ei.enclosureLength) / 1048576).toFixed(1)} MB` : ""));
    s("Explícito", txt(ei.explicit)); s("Palabras clave", txt(ei.keywords)); s("Enlace", txt(ei.link), txt(ei.link));
  }
  const autor = ep?.podcast_author ?? pod?.author;
  s("Autor", autor ?? undefined);
  s("Web del podcast", txt(pi.link), txt(pi.link));
  s("Feed", ep?.feed_url ?? pod?.feed_url, ep?.feed_url ?? pod?.feed_url);
  s("Idioma", txt(pi.language)); s("Tipo de podcast", txt(pi.type)); s("Categorías", txt(pi.categories));
  s("Explícito (podcast)", txt(pi.explicit)); s("Copyright", txt(pi.copyright));
  const notas = ep ? ep.description : pod?.description;
  const conEnlace = caps.filter((c) => c.url);

  return (
    <Modal title={ep ? "Información del episodio" : "Información del podcast"} onClose={onClose} className="info-modal">
      {!cargado ? <p className="muted">Cargando…</p> : (
        <>
          <p><strong>{titulo}</strong>{ep && <><br /><span className="muted">{ep.podcast_title}</span></>}</p>
          {ep && <><h3>Tu nota{nota > 0 ? ` (${notaTxt(nota)})` : ""}</h3><Estrellas valor={nota} onChange={valorar} size={24} texto={false} /></>}
          <Seccion titulo="Tags 2.0">
            {filas.length ? <ul className="info-lista">{filas.map((f, i) => <FilaUi key={i} f={f} />)}</ul>
              : <p className="muted">{ep ? "Este episodio no trae etiquetas Podcasting 2.0." : "Este podcast no trae etiquetas Podcasting 2.0."}</p>}
          </Seccion>
          {datos.length > 0 && <Seccion titulo="Datos"><ul className="info-lista">{datos.map((f, i) => <FilaUi key={i} f={f} />)}</ul></Seccion>}
          {notas && <Seccion titulo={ep ? "Notas del episodio" : "Descripción"}><p className="desc info-notas"><Enlazado texto={notas} /></p></Seccion>}
          {conEnlace.length > 0 && (
            <Seccion titulo="Enlaces de los capítulos">
              <ul className="info-lista">{conEnlace.map((c, i) => <FilaUi key={i} f={{ etiqueta: `${duracion(c.startMs / 1000)} · ${c.title}`, valor: c.url!, url: c.url }} />)}</ul>
            </Seccion>
          )}
        </>
      )}
    </Modal>
  );
}

/** Subtítulos dentro del reproductor: la línea que suena va resaltada y sigue al audio; pulsar una línea salta a ese punto. */
export function TranscriptPanel({ episodioId }: { episodioId: number }) {
  const [lineas, setLineas] = useState<LineaTranscripcion[] | null>(null);
  const [seguir, setSeguir] = useState(true);
  const s = usePlayer();
  const caja = useRef<HTMLDivElement>(null);
  const actual = useRef<HTMLLIElement>(null);
  useEffect(() => { setLineas(null); api.transcripcion(episodioId).then(setLineas, () => setLineas([])); }, [episodioId]);
  const conTiempo = !!lineas?.some((l) => l.startMs >= 0);
  const t = s.episode?.id === episodioId ? s.time * 1000 : -1;
  let idx = -1;
  if (conTiempo && t >= 0) lineas!.forEach((l, i) => { if (l.startMs >= 0 && l.startMs <= t) idx = i; });
  // Se mueve solo la caja de subtítulos, no toda la pantalla
  useEffect(() => {
    const c = caja.current, li = actual.current;
    if (seguir && c && li) c.scrollTo({ top: li.offsetTop - c.clientHeight / 3, behavior: "smooth" });
  }, [idx, seguir]);
  return (
    <section className="np-subs glass" id="np-subtitulos" aria-label="Subtítulos">
      <div className="np-subs-head">
        <h3>Subtítulos</h3>
        {conTiempo && <button className="glass-btn glass pill" onClick={() => setSeguir(!seguir)} aria-pressed={seguir}>{seguir ? "Siguiendo" : "Seguir la línea"}</button>}
      </div>
      <div className="np-subs-body" ref={caja}>
        {lineas === null ? <p className="muted">Descargando…</p> : lineas.length === 0 ? <p className="muted">No se ha podido descargar la transcripción.</p> : (
          <ol className="transcript">
            {lineas.map((l, i) => (
              <li key={i} ref={i === idx ? actual : undefined} className={i === idx ? "on" : ""}>
                <button onClick={() => l.startMs >= 0 && (setSeguir(true), seek(l.startMs / 1000))} disabled={l.startMs < 0}>
                  {(l.startMs >= 0 || l.speaker) && <span className="muted small">{junta(l.startMs >= 0 && duracion(l.startMs / 1000), l.speaker)}</span>}
                  <span>{l.text}</span>
                </button>
              </li>
            ))}
          </ol>
        )}
      </div>
    </section>
  );
}

/** Letra de la canción que suena: sincronizada (la línea que suena va resaltada; pulsar salta) o sin tiempos. */
export function LetraPanel({ cancion, episodioId }: { cancion: Cancion; episodioId: number }) {
  const [letra, setLetra] = useState<Letra | null | undefined>(undefined);
  const [seguir, setSeguir] = useState(true);
  const s = usePlayer();
  const caja = useRef<HTMLDivElement>(null);
  const actual = useRef<HTMLLIElement>(null);
  useEffect(() => { setLetra(undefined); api.letra(cancion).then(setLetra, () => setLetra(null)); }, [cancion.id]);
  const [completa, setCompleta] = useState(false);
  useEffect(() => {
    if (!completa) return;
    const tecla = (e: KeyboardEvent) => e.key === "Escape" && setCompleta(false);
    window.addEventListener("keydown", tecla);
    return () => window.removeEventListener("keydown", tecla);
  }, [completa]);
  const t = s.episode?.id === episodioId ? s.time * 1000 : -1;
  let idx = -1;
  if (letra?.sincronizada && t >= 0) letra.lineas.forEach((l, i) => { if (l.startMs <= t) idx = i; });
  useEffect(() => {
    const c = caja.current, li = actual.current;
    if (seguir && c && li) c.scrollTo({ top: li.offsetTop - c.clientHeight / 3, behavior: "smooth" });
  }, [idx, seguir]);
  return (
    <section className={`np-subs glass letra${completa ? " letra-completa" : ""}`} id="np-subtitulos" aria-label="Letra">
      <div className="np-subs-head">
        <h3>{completa ? `${cancion.titulo} · ${cancion.artista}` : "Letra"}</h3>
        <span className="upnext-btns">
        <button className="glass-btn glass pill" onClick={() => setCompleta(!completa)} title={completa ? "Salir de la pantalla completa (Esc)" : "Letra a pantalla completa"}>{completa ? "Cerrar" : "Pantalla completa"}</button>
        {letra?.sincronizada && <button className="glass-btn glass pill" onClick={() => setSeguir(!seguir)} aria-pressed={seguir}>{seguir ? "Siguiendo" : "Seguir la línea"}</button>}
        </span>
      </div>
      <div className="np-subs-body" ref={caja}>
        {letra === undefined ? <p className="muted">Buscando la letra…</p> : letra === null || letra.lineas.length === 0 ? <p className="muted">No he encontrado la letra de esta canción.</p> : (
          <>
            <ol className="transcript">
              {letra.lineas.map((l, i) => (
                <li key={i} ref={i === idx ? actual : undefined} className={i === idx ? "on" : ""}>
                  <button onClick={() => l.startMs >= 0 && (setSeguir(true), seek(l.startMs / 1000))} disabled={l.startMs < 0}><span>{l.text || "\u00a0"}</span></button>
                </li>
              ))}
            </ol>
            <p className="muted small">{letra.sincronizada ? "Sincronizada" : "Sin sincronizar"} · {letra.origen}</p>
          </>
        )}
      </div>
    </section>
  );
}
