// La misma canción (la de Spotify) dentro de tu música. Mismas reglas de limpieza que server/src/casar.ts.
const llano = (s: string) => s.toLowerCase().normalize("NFD").replace(/[^a-z0-9]/g, "");
const COLA = /\s+-\s+[^-]*\b(remaster(ed|izado)?|version|versión|mix|remix|edit|mono|stereo|single|radio|live|bonus|deluxe|\d{4})\b.*$/i;
const PARENTESIS = /\s*[([][^)\]]*\b(remaster(ed|izado)?|feat\.?|ft\.?|with|con|version|versión|mix|edit|mono|stereo|remix|single|radio|bonus|deluxe|\d{4})\b[^)\]]*[)\]]/gi;
const sinColetillas = (t: string) => t.replace(PARENTESIS, "").replace(COLA, "").trim() || t;
const sinThe = (a: string) => a.trim().replace(/^the\s+/i, "");
const artista = (a: string) => llano(sinThe(a).split(/\s+(?:feat\.?|ft\.?|featuring)\s+|[;,/&•]/i)[0]) || llano(a);

export async function enTuBiblioteca<T extends { titulo: string; artista: string }>(c: { titulo: string; artista: string }, buscar: (q: string) => Promise<T[]>): Promise<T | null> {
  const titulo = sinColetillas(c.titulo), t = llano(titulo), a = artista(c.artista);
  const iguales = (l: T[]) => l.filter((x) => llano(sinColetillas(x.titulo)) === t);
  const vale = (l: T[]) => iguales(l).find((x) => artista(x.artista) === a) ?? (a === "variousartists" || a === "variosartistas" ? iguales(l)[0] : undefined);
  // Primero con el artista (un título corriente da demasiados resultados); si no, solo el título
  return vale(await buscar(`${titulo} ${c.artista}`)) ?? vale(await buscar(titulo)) ?? null;
}
