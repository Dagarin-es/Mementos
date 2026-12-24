package es.dagarin.mementos

import es.dagarin.mementos.data.Spotify
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SpotifyTest {
    private fun zip(nombre: String, texto: String): ByteArray {
        val b = ByteArrayOutputStream()
        ZipOutputStream(b).use { it.putNextEntry(ZipEntry(nombre)); it.write(texto.toByteArray()); it.closeEntry() }
        return b.toByteArray()
    }

    private fun linea(ts: String, ms: Long, titulo: String?) =
        """{"ts":"$ts","ms_played":$ms,"ip_addr":"1.2.3.4","master_metadata_track_name":${titulo?.let { "\"$it\"" }},"master_metadata_album_artist_name":"Artista","master_metadata_album_album_name":"Disco","spotify_track_uri":"spotify:track:abc"}"""

    @Test fun soloCancionesDe30sYSinDuplicar() {
        val json = "[" + listOf(
            linea("2019-03-01T10:00:00Z", 200_000, "Una"), linea("2019-03-01T10:00:00Z", 200_000, "Una"),
            linea("2019-03-02T10:00:00Z", 10_000, "Saltada"), linea("2019-03-03T10:00:00Z", 900_000, null),
        ).joinToString(",") + "]"
        val l = Spotify.leer(ByteArrayInputStream(zip("Spotify Extended Streaming History/Streaming_History_Audio_2019.json", json)))
        assertEquals(listOf("Una"), l.map { it.titulo })
        assertEquals("sp:abc", l[0].songId)
        assertEquals("Disco", l[0].album)
    }

    @Test(expected = IllegalArgumentException::class) fun elPaqueteDeUnAnioSeRechaza() {
        Spotify.leer(ByteArrayInputStream(zip("MyData/StreamingHistory_music_0.json", "[]")))
    }
}
