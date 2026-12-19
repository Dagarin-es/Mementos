package es.dagarin.mementos

import es.dagarin.mementos.data.Letras
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LetrasTest {
    @Test fun lrcConVariasMarcasYOffset() {
        val l = Letras.parseLrc("[offset:+500]\n[00:01.50][00:10.00]Hola\n[01:01.03]Adiós\n[ar:Alguien]")
        assertEquals(listOf(1000L, 9500L, 60530L), l.map { it.startMs })
        assertEquals(listOf("Hola", "Hola", "Adiós"), l.map { it.text })
    }
    @Test fun planaQuitaFinalesVacios() {
        val l = Letras.plana("uno\r\ndos\n\n")
        assertEquals(listOf("uno", "dos"), l.map { it.text })
        assertTrue(l.all { it.startMs < 0 })
    }
    @Test fun lrclibPrefiereSincronizada() {
        val o = JSONObject("""{"syncedLyrics":"[00:02.00]a","plainLyrics":"a"}""")
        val r = Letras.deLrclib(o)!!
        assertTrue(r.sincronizada); assertEquals(2000L, r.lineas[0].startMs)
        val p = Letras.deLrclib(JSONObject("""{"syncedLyrics":null,"plainLyrics":"x\ny"}"""))!!
        assertFalse(p.sincronizada); assertEquals(2, p.lineas.size)
    }
    @Test fun openSubsonic() {
        val j = JSONObject("""{"lyricsList":{"structuredLyrics":[{"synced":true,"offset":100,"line":[{"start":1000,"value":"hola"}]}]}}""")
        assertEquals(1100L, Letras.deSubsonic(j)!!.lineas[0].startMs)
        assertEquals(null, Letras.deSubsonic(JSONObject("""{}""")))
    }

    @Test fun cacheDeLetras() {
        val dir = java.nio.file.Files.createTempDirectory("letras").toFile()
        val g = es.dagarin.mementos.data.LetrasGuardadas(dir)
        assertEquals(null, g.estado("x/1"))
        g.guardar("x/1", es.dagarin.mementos.data.LetraCancion(listOf(es.dagarin.mementos.data.TranscriptLine(1500, null, "hola")), true, "LRCLIB"))
        assertEquals(true, g.estado("x/1"))
        val l = g.leer("x/1")!!
        assertEquals(1500L, l.lineas[0].startMs); assertEquals("hola", l.lineas[0].text); assertTrue(l.sincronizada)
        g.guardar("y", null)
        assertEquals(false, g.estado("y"))
        g.guardar("y", es.dagarin.mementos.data.LetraCancion(listOf(es.dagarin.mementos.data.TranscriptLine(-1, null, "a")), false, "tu servidor"))
        assertEquals(true, g.estado("y"))
        g.borrarTodo(); assertEquals(null, g.estado("y"))
    }
}
