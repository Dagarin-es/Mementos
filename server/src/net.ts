// Descargas desde internet (feeds, capítulos): con tiempo máximo y tamaño máximo.
import { readFileSync } from "node:fs";

export const APP_VERSION: string = (() => {
  for (const p of ["../../package.json", "../package.json"]) {
    try {
      return JSON.parse(readFileSync(new URL(p, import.meta.url), "utf8")).version as string;
    } catch {
      /* siguiente */
    }
  }
  return "0.0.0";
})();

const MAX_BYTES = 25 * 1024 * 1024;

export async function fetchText(url: string, timeoutMs = 30_000): Promise<string> {
  let u: URL;
  try {
    u = new URL(url);
  } catch {
    throw new Error("La dirección no es válida");
  }
  if (u.protocol !== "http:" && u.protocol !== "https:") throw new Error("La dirección debe empezar por http:// o https://");
  const res = await fetch(u, {
    signal: AbortSignal.timeout(timeoutMs),
    redirect: "follow",
    headers: { "User-Agent": `Mementos/${APP_VERSION} (podcast; +https://github.com/Dagarin-es/Mementos)`, Accept: "*/*" },
  });
  if (!res.ok) throw new Error(`El servidor respondió ${res.status}`);
  const len = Number(res.headers.get("content-length") ?? 0);
  if (len > MAX_BYTES) throw new Error("El fichero es demasiado grande");
  const reader = res.body?.getReader();
  if (!reader) return "";
  const chunks: Uint8Array[] = [];
  let total = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    total += value.length;
    if (total > MAX_BYTES) {
      await reader.cancel();
      throw new Error("El fichero es demasiado grande");
    }
    chunks.push(value);
  }
  return new TextDecoder("utf-8").decode(Buffer.concat(chunks));
}
