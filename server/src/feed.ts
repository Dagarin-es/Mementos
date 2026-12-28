// Lector de feeds RSS de podcast y de capítulos (Podcasting 2.0). Misma lógica que RssParser.kt de la app.
import { XMLParser } from "fast-xml-parser";

export interface ParsedEpisode {
  guid: string;
  title: string;
  description: string | null;
  pubDate: number;
  audioUrl: string;
  imageUrl: string | null;
  durationSec: number;
  chaptersUrl: string | null;
  tagsJson: string | null;
}

export interface ParsedFeed {
  title: string;
  author: string | null;
  imageUrl: string | null;
  description: string | null;
  link: string | null;
  tagsJson: string | null;
  episodes: ParsedEpisode[];
}

export interface Chapter {
  startMs: number;
  title: string;
  imageUrl: string | null;
  url: string | null;
}

type Node = Record<string, unknown>;

const xml = new XMLParser({
  ignoreAttributes: false,
  attributeNamePrefix: "@_",
  parseTagValue: false,
  parseAttributeValue: false,
  trimValues: true,
  processEntities: true,
  htmlEntities: true,
  isArray: (name) => name === "item",
});

function arr<T>(v: T | T[] | undefined): T[] {
  return v === undefined || v === null ? [] : Array.isArray(v) ? v : [v];
}

/** Texto de un nodo: cadena directa o el «#text» de un nodo con atributos. */
function text(v: unknown): string | null {
  if (v === undefined || v === null) return null;
  if (Array.isArray(v)) return text(v[0]);
  if (typeof v === "string") return v;
  if (typeof v === "number" || typeof v === "boolean") return String(v);
  if (typeof v === "object") return text((v as Node)["#text"]);
  return null;
}

function attr(v: unknown, name: string): string | null {
  for (const n of arr(v as Node | Node[])) {
    if (n && typeof n === "object") {
      const a = (n as Node)["@_" + name];
      if (typeof a === "string" && a.trim()) return a.trim();
    }
  }
  return null;
}

export function parseDuration(s: string | null): number {
  if (!s) return 0;
  const parts = s.trim().split(":").map((p) => Number(p));
  if (parts.some((n) => Number.isNaN(n))) return 0;
  if (parts.length === 1) return Math.floor(parts[0]);
  if (parts.length === 2) return parts[0] * 60 + Math.floor(parts[1]);
  return parts[0] * 3600 + parts[1] * 60 + Math.floor(parts[2]);
}

export function parseDate(s: string | null): number {
  if (!s) return 0;
  const t = Date.parse(s.trim());
  if (!Number.isNaN(t)) return t;
  // «Tue, 5 Mar 2024 10:00:00 CEST» y similares: quita la zona desconocida y prueba en UTC.
  const t2 = Date.parse(s.trim().replace(/\s+[A-Z]{3,5}$/, " +0000"));
  return Number.isNaN(t2) ? 0 : t2;
}

/** Entidades con nombre que aparecen en feeds en castellano (a veces dos veces codificadas: «&amp;iacute;»). */
const ENTIDADES: Record<string, string> = {
  aacute: "á", eacute: "é", iacute: "í", oacute: "ó", uacute: "ú", Aacute: "Á", Eacute: "É", Iacute: "Í", Oacute: "Ó", Uacute: "Ú",
  ntilde: "ñ", Ntilde: "Ñ", uuml: "ü", Uuml: "Ü", agrave: "à", egrave: "è", ograve: "ò", ccedil: "ç", Ccedil: "Ç",
  iexcl: "¡", iquest: "¿", ordf: "ª", ordm: "º", laquo: "«", raquo: "»", hellip: "…", mdash: "—", ndash: "–",
  lsquo: "‘", rsquo: "’", ldquo: "“", rdquo: "”", euro: "€", copy: "©", reg: "®", trade: "™", middot: "·", deg: "°", bull: "•",
  nbsp: " ", amp: "&", lt: "<", gt: ">", quot: '"', apos: "'",
};

/** Etiquetas que vienen escapadas dos veces («&lt;span style=…&gt;»): se devuelven a etiquetas para poder quitarlas. */
const ESCAPADA = /&lt;(\/?(?:a|b|i|u|p|br|hr|em|ul|ol|li|div|img|pre|sub|sup|font|span|table|tbody|tr|td|th|small|strong|figure|iframe|blockquote|h[1-6])(?![\w-])(?:(?!&gt;|<)[\s\S])*?)&gt;/gi;
const desescapar = (html: string) => html.replace(ESCAPADA, (_, t: string) => `<${t.replace(/&quot;/g, '"').replace(/&#39;|&apos;/g, "'").replace(/&amp;/g, "&")}>`);
/** Una etiqueta entera, aunque lleve «>» dentro de un atributo. */
const ETIQUETA = /<[\/!?]?[a-zA-Z][^\s\/<>]*(?:"[^"]*"|'[^']*'|=(?=\s*[^"'\s])|[^"'<>=]|=)*>/g;

/** Quita el HTML de las descripciones y deja texto con saltos de línea. */
export function htmlToText(html: string | null): string | null {
  if (!html) return null;
  const t = desescapar(html)
    .replace(/<!--(?![^<>]*["'])[\s\S]*?-->/g, "")
    .replace(/<(script|style)[\s\S]*?<\/\1>/gi, "")
    // Los enlaces con texto no pierden la dirección: quedan como [texto](dirección) y la web los pinta pulsables
    .replace(/<a\b[^>]*?\bhref\s*=\s*["']((?:https?:|mailto:)[^"']+)["'][^>]*>([\s\S]*?)<\/a>/gi, (_, url: string, dentro: string) => {
      const txt = dentro.replace(ETIQUETA, "").replace(/\s+/g, " ").trim().replace(/\[/g, "(").replace(/\]/g, ")");
      const limpia = url.trim().replace(/ /g, "%20").replace(/\(/g, "%28").replace(/\)/g, "%29");
      const pelado = (s: string) => s.toLowerCase().replace(/^(https?:\/\/|mailto:)(www\.)?|^www\./, "").replace(/\/$/, "");
      if (!txt) return dentro.includes("<img") ? "" : limpia;
      return pelado(txt) === pelado(url) ? limpia : `[${txt}](${limpia})`;
    })
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<\/(p|div|li|h[1-6])>/gi, "\n")
    .replace(/<li[^>]*>/gi, "• ")
    .replace(ETIQUETA, "")
    // Etiqueta que el feed dejó cortada al final
    .trimEnd().replace(/<\/?[a-z][a-z0-9]{0,11}(?:\s+[a-z-]+\s*=[^<>]*)?$|<\/?$/i, "")
    .replace(/&nbsp;/g, " ")
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&apos;/g, "'")
    .replace(/&([a-z]+);/gi, (m, n: string) => ENTIDADES[n] ?? m)
    .replace(/&#(\d+);/g, (_, n) => String.fromCodePoint(Number(n)))
    .replace(/&#x([0-9a-f]+);/gi, (_, n) => String.fromCodePoint(parseInt(n, 16)))
    .replace(/[ \t]+\n/g, "\n")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
  return t || null;
}

/** Busca el prefijo que el feed usa para un espacio de nombres (normalmente «itunes» y «podcast»). */
function prefixFor(root: Node, needle: string, fallback: string): string {
  for (const [k, v] of Object.entries(root)) {
    if (k.startsWith("@_xmlns:") && typeof v === "string" && v.toLowerCase().includes(needle)) {
      return k.slice("@_xmlns:".length);
    }
  }
  return fallback;
}

/** Una etiqueta como la guarda también la app: nombre (sin prefijo), atributos, texto y etiquetas hijas. */
export interface Tag { name: string; attrs: Record<string, string>; text: string; children: Tag[] }

function toTags(name: string, v: unknown): Tag[] {
  return arr(v as unknown).map((n): Tag => {
    if (n === null || typeof n !== "object") return { name, attrs: {}, text: n === undefined || n === null ? "" : String(n), children: [] };
    const o = n as Node;
    const attrs: Record<string, string> = {};
    const children: Tag[] = [];
    for (const [k, val] of Object.entries(o)) {
      if (k.startsWith("@_")) attrs[k.slice(2)] = String(val);
      else if (k !== "#text") children.push(...toTags(k.includes(":") ? k.split(":").pop()! : k, val));
    }
    return { name, attrs, text: typeof o["#text"] === "string" ? (o["#text"] as string).trim() : "", children };
  });
}

/** Todas las etiquetas del espacio de nombres Podcasting 2.0 de un nodo (canal o episodio), también las que no conocemos. */
function podTags(node: Node, pod: string): Tag[] {
  const out: Tag[] = [];
  for (const [k, v] of Object.entries(node)) if (k.startsWith(pod + ":")) out.push(...toTags(k.slice(pod.length + 1), v));
  return out;
}

const pack = (tags: Tag[], info: Record<string, string | string[]>) => {
  const i = Object.fromEntries(Object.entries(info).filter(([, v]) => (Array.isArray(v) ? v.length > 0 : v !== "" && v != null)));
  return tags.length || Object.keys(i).length ? JSON.stringify({ tags, info: i }) : null;
};

export function parseFeed(body: string): ParsedFeed {
  let doc: Node;
  try {
    doc = xml.parse(body) as Node;
  } catch {
    throw new Error("No parece un feed de podcast");
  }
  const rss = doc["rss"] as Node | undefined;
  const channel = (rss && (arr(rss["channel"] as Node)[0] as Node)) || undefined;
  if (!rss || !channel) throw new Error("No parece un feed de podcast");
  const it = prefixFor(rss, "itunes", "itunes");
  const pod = prefixFor(rss, "podcastindex", "podcast");

  const title = (text(channel["title"]) ?? "").trim();
  if (!title) throw new Error("No parece un feed de podcast");

  const chImage =
    attr(channel[`${it}:image`], "href") ??
    (text((arr(channel["image"] as Node)[0] as Node | undefined)?.["url"]) ?? null);

  const episodes: ParsedEpisode[] = [];
  for (const item of arr(channel["item"] as Node[])) {
    const audio = attr(item["enclosure"], "url");
    if (!audio) continue;
    const desc =
      text(item["content:encoded"]) ?? text(item["description"]) ?? text(item[`${it}:summary`]);
    const guid = (text(item["guid"]) ?? "").trim();
    const einfo: Record<string, string> = {
      season: text(item[`${it}:season`]) ?? "", episode: text(item[`${it}:episode`]) ?? "", episodeType: text(item[`${it}:episodeType`]) ?? "",
      explicit: text(item[`${it}:explicit`]) ?? "", keywords: text(item[`${it}:keywords`]) ?? "", link: text(item["link"]) ?? "",
      enclosureType: attr(item["enclosure"], "type") ?? "", enclosureLength: attr(item["enclosure"], "length") ?? "",
    };
    episodes.push({
      guid: guid || audio,
      title: (text(item["title"]) ?? "").trim() || "Sin título",
      description: htmlToText(desc),
      pubDate: parseDate(text(item["pubDate"])),
      audioUrl: audio,
      imageUrl: attr(item[`${it}:image`], "href"),
      durationSec: parseDuration(text(item[`${it}:duration`])),
      chaptersUrl: attr(item[`${pod}:chapters`], "url"),
      tagsJson: pack(podTags(item, pod), einfo),
    });
  }

  return {
    title,
    author: text(channel[`${it}:author`])?.trim() || null,
    imageUrl: chImage,
    description: htmlToText(text(channel["description"]) ?? text(channel[`${it}:summary`])),
    link: text(channel["link"])?.trim() || null,
    tagsJson: pack(podTags(channel, pod), {
      link: text(channel["link"]) ?? "", language: text(channel["language"]) ?? "", copyright: text(channel["copyright"]) ?? "",
      explicit: text(channel[`${it}:explicit`]) ?? "", type: text(channel[`${it}:type`]) ?? "",
      categories: arr(channel[`${it}:category`] as Node | Node[]).map((c) => attr(c, "text")).filter((c): c is string => !!c),
    }),
    episodes,
  };
}

export function parseChapters(json: string): Chapter[] {
  const o = JSON.parse(json) as { chapters?: unknown };
  if (!Array.isArray(o.chapters)) return [];
  const out: Chapter[] = [];
  for (const c of o.chapters as Node[]) {
    if (!c || typeof c !== "object") continue;
    if (c["toc"] === false) continue;
    out.push({
      startMs: Math.round(Number(c["startTime"] ?? 0) * 1000) || 0,
      title: typeof c["title"] === "string" ? c["title"] : "",
      imageUrl: typeof c["img"] === "string" && c["img"] ? c["img"] : null,
      url: typeof c["url"] === "string" && c["url"] ? c["url"] : null,
    });
  }
  return out.sort((a, b) => a.startMs - b.startMs);
}
