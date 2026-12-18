// Transcripciones de Podcasting 2.0 (podcast:transcript): elige la mejor del feed y la convierte a líneas con tiempo.
// Misma lógica que Tags.kt de la app.
export interface TranscriptLine { startMs: number; speaker: string | null; text: string }
export interface TranscriptSrc { url: string; type: string; language: string | null }

const rank = (t: string): number => {
  t = t.toLowerCase();
  if (t.includes("json")) return 0;
  if (t.includes("vtt")) return 1;
  if (t.includes("srt") || t.includes("subrip")) return 2;
  if (t.includes("plain")) return 3;
  if (t.includes("html")) return 4;
  return 5;
};

/** Las transcripciones que ofrece el episodio, la más fácil de leer primero. */
export function rankTranscripts(list: TranscriptSrc[]): TranscriptSrc[] {
  return [...list].sort((a, b) => rank(a.type) - rank(b.type));
}

const stripHtml = (t: string) =>
  t.replace(/<(script|style)[\s\S]*?<\/\1>/gi, "").replace(/<br\s*\/?>/gi, "\n").replace(/<\/(p|div|li|h[1-6])>/gi, "\n\n")
    .replace(/<[^>]+>/g, "").replace(/&nbsp;/g, " ").replace(/&amp;/g, "&").replace(/&lt;/g, "<").replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"').replace(/&#39;/g, "'");

function plain(t: string): TranscriptLine[] {
  return t.split(/\n\s*\n|\r\n\s*\r\n/).map((s) => s.trim().replace(/\s+/g, " ")).filter(Boolean)
    .map((text) => ({ startMs: -1, speaker: null, text }));
}

function clock(s: string): number {
  const p = s.trim().replace(",", ".").split(":").map(Number);
  if (p.some((n) => Number.isNaN(n))) return -1;
  const sec = p.length === 3 ? p[0] * 3600 + p[1] * 60 + p[2] : p.length === 2 ? p[0] * 60 + p[1] : p[0];
  return Math.round(sec * 1000);
}

function cues(t: string): TranscriptLine[] {
  const out: TranscriptLine[] = [];
  for (const block of t.replace(/\r/g, "").split(/\n\s*\n/)) {
    const lines = block.split("\n");
    const i = lines.findIndex((l) => l.includes("-->"));
    if (i < 0) continue;
    const start = clock(lines[i].split("-->")[0]);
    let text = lines.slice(i + 1).join(" ").trim();
    let speaker: string | null = null;
    const v = /^<v\s+([^>]+)>/.exec(text);
    if (v) speaker = v[1].trim();
    text = text.replace(/<[^>]+>/g, "").replace(/\s+/g, " ").trim();
    if (text) out.push({ startMs: start, speaker, text });
  }
  return out;
}

function json(t: string): TranscriptLine[] {
  const o = JSON.parse(t) as { segments?: Record<string, unknown>[] };
  if (!Array.isArray(o.segments)) return [];
  const out: TranscriptLine[] = [];
  for (const s of o.segments) {
    const text = typeof s.body === "string" ? s.body.trim() : "";
    if (!text) continue;
    out.push({
      startMs: s.startTime === undefined ? -1 : Math.round(Number(s.startTime) * 1000),
      speaker: typeof s.speaker === "string" && s.speaker ? s.speaker : null,
      text,
    });
  }
  return out;
}

export function parseTranscript(body: string, type: string): TranscriptLine[] {
  const t = type.toLowerCase();
  const b = body.trim();
  try {
    if (t.includes("json") || b.startsWith("{")) return json(b);
    if (t.includes("vtt") || b.startsWith("WEBVTT") || t.includes("srt") || t.includes("subrip") || b.includes("-->")) return cues(b);
    if (t.includes("html")) return plain(stripHtml(b));
  } catch { /* se trata como texto */ }
  return plain(b);
}
