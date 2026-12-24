// Lee y escribe OPML (lo que exportan Pocket Casts, AntennaPod, Overcast…). Igual que Opml.kt.
import { XMLParser } from "fast-xml-parser";

export interface OpmlFeed {
  url: string;
  title: string | null;
}

const xml = new XMLParser({ ignoreAttributes: false, attributeNamePrefix: "@_", parseTagValue: false });

export function parseOpml(body: string): { title: string | null; feeds: OpmlFeed[] } {
  const doc = xml.parse(body) as Record<string, any>;
  const opml = doc["opml"];
  if (!opml) throw new Error("No parece un OPML");
  const feeds = new Map<string, OpmlFeed>();
  const walk = (node: unknown) => {
    for (const o of Array.isArray(node) ? node : node ? [node] : []) {
      if (!o || typeof o !== "object") continue;
      const get = (n: string) => {
        for (const [k, v] of Object.entries(o)) if (k.toLowerCase() === "@_" + n.toLowerCase()) return String(v).trim();
        return "";
      };
      const url = get("xmlUrl");
      if (url && !feeds.has(url)) feeds.set(url, { url, title: get("title") || get("text") || null });
      walk((o as Record<string, unknown>)["outline"]);
    }
  };
  walk(opml["body"]?.["outline"]);
  const t = opml["head"]?.["title"];
  return { title: typeof t === "string" && t.trim() ? t.trim() : null, feeds: [...feeds.values()] };
}

const esc = (s: string) =>
  s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;").replace(/'/g, "&apos;");

/** Con `carpetas` (tus listas) los podcasts van dentro de su carpeta; los que no están en ninguna, sueltos. */
export function writeOpml(title: string, podcasts: { title: string; feed_url: string }[], carpetas: { nombre: string; podcasts: { title: string; feed_url: string }[] }[] = []): string {
  const linea = (p: { title: string; feed_url: string }, sangria: string) => `${sangria}<outline type="rss" text="${esc(p.title)}" title="${esc(p.title)}" xmlUrl="${esc(p.feed_url)}"/>`;
  const dentro = new Set(carpetas.flatMap((c) => c.podcasts.map((p) => p.feed_url)));
  const lines = [
    ...carpetas.filter((c) => c.podcasts.length).flatMap((c) => [`    <outline text="${esc(c.nombre)}" title="${esc(c.nombre)}">`, ...c.podcasts.map((p) => linea(p, "      ")), "    </outline>"]),
    ...podcasts.filter((p) => !dentro.has(p.feed_url)).map((p) => linea(p, "    ")),
  ];
  return `<?xml version="1.0" encoding="UTF-8"?>\n<opml version="2.0">\n  <head><title>${esc(title)}</title></head>\n  <body>\n${lines.join("\n")}${lines.length ? "\n" : ""}  </body>\n</opml>\n`;
}
