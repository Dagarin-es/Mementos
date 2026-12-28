package es.dagarin.mementos.data

/** Lo que se entiende de una orden de voz («pon X en Mementos»). Sin Android, para poder probarlo. */
object Voz {
    data class Orden(val texto: String, val podcast: Boolean, val musica: Boolean)

    fun llano(s: String): String = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9ñ]+"), " ").trim()

    private val DE_PODCAST = setOf("podcast", "podcasts", "episodio", "programa")
    private val DE_MUSICA = setOf("musica", "cancion", "canciones", "disco", "album", "playlist", "lista", "artista", "grupo")
    private val RELLENO = setOf("pon", "ponme", "reproduce", "escuchar", "el", "la", "los", "las", "un", "una", "mi", "mis", "del", "de", "mementos")

    fun entender(consulta: String): Orden {
        var palabras = llano(consulta).removeSuffix(" en mementos").split(' ').filter { it.isNotEmpty() }
        var podcast = false
        var musica = false
        // Solo se quitan las palabras de arranque: un «de» o un «la» en medio del título se respetan
        while (palabras.isNotEmpty()) {
            val p = palabras.first()
            if (p in DE_PODCAST) podcast = true else if (p in DE_MUSICA) musica = true else if (p !in RELLENO) break
            palabras = palabras.drop(1)
        }
        return Orden(palabras.joinToString(" "), podcast, musica)
    }

    /** El que mejor casa con lo dicho: primero el igual, luego el que lo contiene. */
    fun <T> elegir(texto: String, lista: List<T>, nombre: (T) -> String): T? {
        if (texto.isEmpty()) return null
        return lista.firstOrNull { llano(nombre(it)) == texto }
            ?: lista.firstOrNull { val n = llano(nombre(it)); " $texto " in " $n " }
            ?: lista.firstOrNull { val n = llano(nombre(it)); n.length >= 4 && " $n " in " $texto " }
    }
}
