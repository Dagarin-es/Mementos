package es.dagarin.mementos.data

/** Formas de ordenar Novedades y Podcasts (menú de la cabecera). */
enum class Orden(val label: String) {
    NUEVO("Más nuevo primero"),
    ANTIGUO("Más antiguo primero"),
    AZ("Alfabético (A → Z)"),
    ZA("Alfabético inverso (Z → A)"),
    LARGO("Más largo primero"),
    CORTO("Más corto primero"),
    MANUAL("Mi orden (arrastrando)"),
}

/** Los que se ofrecen en cada pestaña. */
val ORDENES_NOVEDADES = listOf(Orden.NUEVO, Orden.ANTIGUO, Orden.AZ, Orden.ZA, Orden.LARGO, Orden.CORTO, Orden.MANUAL)
val ORDENES_PODCASTS = listOf(Orden.NUEVO, Orden.ANTIGUO, Orden.AZ, Orden.ZA)

object Ordenar {
    /** Novedades según el orden elegido. `manual` son los ids en el orden que dejó el usuario arrastrando. */
    fun novedades(items: List<NewsItem>, orden: Orden, manual: List<Long>): List<NewsItem> {
        fun titulo(n: NewsItem) = n.episode.title.lowercase()
        val base = items.sortedWith(compareByDescending<NewsItem> { it.episode.pubDate }.thenByDescending { it.episode.id })
        return when (orden) {
            Orden.NUEVO -> base
            Orden.ANTIGUO -> base.reversed()
            Orden.AZ -> items.sortedBy { titulo(it) }
            Orden.ZA -> items.sortedByDescending { titulo(it) }
            Orden.LARGO -> items.sortedWith(compareByDescending<NewsItem> { it.episode.durationSec }.thenByDescending { it.episode.pubDate })
            Orden.CORTO -> items.sortedWith(compareBy<NewsItem> { it.episode.durationSec }.thenByDescending { it.episode.pubDate })
            Orden.MANUAL -> {
                val pos = manual.withIndex().associate { it.value to it.index }
                // Los que llegan nuevos y no están en tu orden, arriba (el más nuevo primero)
                val sin = base.filter { it.episode.id !in pos }
                sin + base.filter { it.episode.id in pos }.sortedBy { pos.getValue(it.episode.id) }
            }
        }
    }

    /** Podcasts: por último episodio o por nombre. */
    fun podcasts(items: List<Podcast>, orden: Orden, ultimo: (Long) -> Long): List<Podcast> = when (orden) {
        Orden.NUEVO -> items.sortedByDescending { ultimo(it.id) }
        Orden.ANTIGUO -> items.sortedBy { ultimo(it.id) }
        Orden.ZA -> items.sortedByDescending { it.title.lowercase() }
        else -> items.sortedBy { it.title.lowercase() }
    }

    /**
     * Guarda el orden de lo que se ve (`visibles`, ya movido) dentro del orden completo: los huecos que ocupaban esos
     * episodios se rellenan con el orden nuevo y lo demás (otras listas) no se mueve.
     */
    fun fusionar(guardado: List<Long>, visibles: List<Long>): List<Long> {
        val set = visibles.toSet()
        val base = visibles.filter { it !in guardado.toSet() } + guardado
        val resultado = base.toMutableList()
        val it = visibles.iterator()
        for (i in resultado.indices) if (resultado[i] in set && it.hasNext()) resultado[i] = it.next()
        return resultado.distinct().take(3000)
    }
}
