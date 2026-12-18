package es.dagarin.mementos

import es.dagarin.mementos.data.Buscador
import es.dagarin.mementos.data.Episode
import es.dagarin.mementos.data.Hallazgo
import es.dagarin.mementos.data.NewsItem
import es.dagarin.mementos.data.Orden
import es.dagarin.mementos.data.Ordenar
import org.junit.Assert.assertEquals
import org.junit.Test

class OrdenBuscadorTest {
    private fun n(id: Long, titulo: String, fecha: Long, dur: Int) = NewsItem(
        Episode(id = id, podcastId = 1, guid = "g$id", title = titulo, description = null, pubDate = fecha, audioUrl = "u", imageUrl = null, durationSec = dur, chaptersUrl = null),
        "P", null,
    )
    private val items = listOf(n(1, "Beta", 100, 600), n(2, "alfa", 300, 60), n(3, "Gamma", 200, 1800))
    private fun ids(l: List<NewsItem>) = l.map { it.episode.id }

    @Test fun ordenaNovedades() {
        assertEquals(listOf(2L, 3L, 1L), ids(Ordenar.novedades(items, Orden.NUEVO, emptyList())))
        assertEquals(listOf(1L, 3L, 2L), ids(Ordenar.novedades(items, Orden.ANTIGUO, emptyList())))
        assertEquals(listOf(2L, 1L, 3L), ids(Ordenar.novedades(items, Orden.AZ, emptyList())))
        assertEquals(listOf(3L, 1L, 2L), ids(Ordenar.novedades(items, Orden.ZA, emptyList())))
        assertEquals(listOf(3L, 1L, 2L), ids(Ordenar.novedades(items, Orden.LARGO, emptyList())))
        assertEquals(listOf(2L, 1L, 3L), ids(Ordenar.novedades(items, Orden.CORTO, emptyList())))
    }

    @Test fun ordenManualPoneArribaLosNuevos() {
        // Orden guardado: 3, 1. El 2 es nuevo y sale el primero.
        assertEquals(listOf(2L, 3L, 1L), ids(Ordenar.novedades(items, Orden.MANUAL, listOf(3, 1))))
    }

    @Test fun fusionaSoloLosHuecosDeLoVisible() {
        // Guardado 1,2,3,4,5; se ve 2,4 y se arrastra a 4,2 → 1,4,3,2,5
        assertEquals(listOf(1L, 4L, 3L, 2L, 5L), Ordenar.fusionar(listOf(1, 2, 3, 4, 5), listOf(4, 2)))
        // Un episodio visible que no estaba guardado va al principio
        assertEquals(listOf(9L, 1L, 2L), Ordenar.fusionar(listOf(1, 2), listOf(9, 1)))
    }

    @Test fun leeApple() {
        val json = """{"results":[{"collectionName":"Hoy por Hoy","artistName":"SER","feedUrl":"https://a.es/feed","artworkUrl600":"https://a.es/i.jpg"},{"collectionName":"Sin feed"}]}"""
        val r = Buscador.parseApple(json)
        assertEquals(1, r.size)
        assertEquals("Hoy por Hoy", r[0].title)
        assertEquals("https://a.es/feed", r[0].feedUrl)
    }

    @Test fun leeFyyd() {
        val json = """{"status":1,"data":[{"title":"Hoy por Hoy","xmlURL":"http://www.a.es/feed/","author":"SER","smallImageURL":"https://f/i.png"}]}"""
        val r = Buscador.parseFyyd(json)
        assertEquals("fyyd", r[0].fuente)
        assertEquals("SER", r[0].author)
    }

    @Test fun juntaYQuitaRepetidos() {
        val a = listOf(Hallazgo("A", null, "https://a.es/feed", null, "Apple Podcasts"), Hallazgo("B", null, "https://b.es/f", null, "Apple Podcasts"))
        val f = listOf(Hallazgo("A", null, "http://www.a.es/feed/", null, "fyyd"), Hallazgo("C", null, "https://c.es/f", null, "fyyd"))
        assertEquals(listOf("A", "B", "C"), Buscador.juntar(listOf(a, f)).map { it.title })
    }
}
