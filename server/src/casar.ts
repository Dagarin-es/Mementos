// Casar una canción escuchada fuera (Spotify) con la de la biblioteca: mismo artista y mismo título, sin las coletillas.
const llano = (s: string) => s.toLowerCase().normalize("NFD").replace(/[^a-z0-9]/g, "");
const COLA = /\s+-\s+[^-]*\b(remaster(ed|izado)?|version|versión|mix|edit|mono|stereo|single|radio|live|bonus|deluxe|\d{4})\b.*$/i;
const PARENTESIS = /\s*[([][^)\]]*\b(remaster(ed|izado)?|feat\.?|ft\.?|with|con|version|versión|mix|edit|mono|stereo|single|radio|bonus|deluxe)\b[^)\]]*[)\]]/gi;

export const tituloLimpio = (t: string) => llano(t.replace(PARENTESIS, "").replace(COLA, "")) || llano(t);
export const artistaPrincipal = (a: string) => llano(a.split(/\s+(?:feat\.?|ft\.?|featuring)\s+|[;,/&•]/i)[0]) || llano(a);
export const claveCancion = (artista: string, titulo: string) => `${artistaPrincipal(artista)}|${tituloLimpio(titulo)}`;
/** Segunda oportunidad: mismo disco y título. Spotify da el artista del disco («Various Artists» en recopilatorios). */
export const claveEnDisco = (album: string, titulo: string) => `disco|${tituloLimpio(album)}|${tituloLimpio(titulo)}`;
