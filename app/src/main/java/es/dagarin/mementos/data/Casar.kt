package es.dagarin.mementos.data

/** Casar una canción escuchada fuera (Spotify) con la de la biblioteca: mismo artista y título, sin coletillas. Igual que `server/src/casar.ts`. */
object Casar {
    private fun llano(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).filter { it in 'a'..'z' || it in '0'..'9' }
    private val COLA = Regex("\\s+-\\s+[^-]*\\b(remaster(ed|izado)?|version|versión|mix|remix|edit|mono|stereo|single|radio|live|bonus|deluxe|\\d{4})\\b.*$", RegexOption.IGNORE_CASE)
    private val PARENTESIS = Regex("\\s*[(\\[][^)\\]]*\\b(remaster(ed|izado)?|feat\\.?|ft\\.?|with|con|version|versión|mix|edit|mono|stereo|remix|single|radio|bonus|deluxe|\\d{4})\\b[^)\\]]*[)\\]]", RegexOption.IGNORE_CASE)
    private val SEPARA = Regex("\\s+(?:feat\\.?|ft\\.?|featuring)\\s+|[;,/&•]", RegexOption.IGNORE_CASE)

    fun titulo(t: String) = llano(t.replace(PARENTESIS, "").replace(COLA, "")).ifEmpty { llano(t) }
    private val THE = Regex("^the\\s+", RegexOption.IGNORE_CASE)
    fun artista(a: String) = llano(a.trim().replace(THE, "").split(SEPARA).first()).ifEmpty { llano(a) }
    fun clave(artista: String, titulo: String) = artista(artista) + "|" + titulo(titulo)
    /** Segunda oportunidad: mismo disco y título. Spotify da el artista del disco («Various Artists» en recopilatorios). */
    fun claveEnDisco(album: String, titulo: String) = "disco|" + titulo(album) + "|" + titulo(titulo)
}
