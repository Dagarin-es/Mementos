package es.dagarin.mementos

import es.dagarin.mementos.data.Episode
import es.dagarin.mementos.data.puntoMs
import org.junit.Assert.assertEquals
import org.junit.Test

class PuntoTest {
    private fun ep(pos: Long, oido: Boolean) = Episode(podcastId = 1, guid = "g", title = "t", description = null, pubDate = 0, audioUrl = "u",
        imageUrl = null, durationSec = 3600, chaptersUrl = null, positionMs = pos, played = oido)

    @Test fun `lo ya escuchado conserva el punto al oirlo otra vez`() {
        assertEquals(180_000L, ep(180_000, true).puntoMs)
        assertEquals(180_000L, ep(180_000, false).puntoMs)
        assertEquals(0L, ep(3_590_000, true).puntoMs)
    }
}
