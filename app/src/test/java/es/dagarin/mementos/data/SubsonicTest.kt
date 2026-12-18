package es.dagarin.mementos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubsonicTest {
    @Test fun tokenEsMd5DeContrasenaMasSal() {
        // Ejemplo de la documentación de Subsonic: contraseña «sesame», sal «c19b2d»
        assertEquals("26719a1196d2a940705a59634eb18eab", Subsonic.token("sesame", "c19b2d"))
    }

    @Test fun normalizaDirecciones() {
        assertEquals("https://musica.ejemplo.es", Subsonic.normalizar("musica.ejemplo.es/"))
        assertEquals("http://192.168.1.20:4533", Subsonic.normalizar(" http://192.168.1.20:4533/rest "))
        assertEquals("https://x.es/navidrome", Subsonic.normalizar("https://x.es/navidrome/"))
        assertNull(Subsonic.normalizar("  "))
    }

    @Test fun construyeLaLlamadaConToken() {
        val u = Subsonic.urlLlamada("http://nas:4533/", "ping", "dani", "sesame", sal = "c19b2d")!!
        assertEquals("/rest/ping.view", u.encodedPath)
        assertEquals("dani", u.queryParameter("u"))
        assertEquals("26719a1196d2a940705a59634eb18eab", u.queryParameter("t"))
        assertEquals("c19b2d", u.queryParameter("s"))
        assertEquals("json", u.queryParameter("f"))
        assertNull(u.queryParameter("p")) // la contraseña nunca viaja en claro
    }

    @Test fun leePingCorrecto() {
        val r = Subsonic.leerPing("En casa", "http://nas", """{"subsonic-response":{"status":"ok","version":"1.16.1","type":"navidrome","serverVersion":"0.54.5","openSubsonic":true}}""", 42)
        assertTrue(r.ok)
        assertEquals("navidrome", r.servidor)
        assertEquals("1.16.1", r.versionApi)
        assertTrue(r.openSubsonic)
        assertTrue(r.resumen().contains("conectado"))
    }

    @Test fun leeErrorDeContrasena() {
        val r = Subsonic.leerPing("Fuera", "https://x", """{"subsonic-response":{"status":"failed","version":"1.16.1","error":{"code":40,"message":"Wrong username or password"}}}""", 10)
        assertFalse(r.ok)
        assertEquals("usuario o contraseña incorrectos", r.error)
    }

    @Test fun noEsSubsonic() {
        assertFalse(Subsonic.leerPing("x", "https://web", "<html>hola</html>", 1).ok)
    }

    @Test fun calidadSegunRed() {
        val c = MusicaConfig(formatoWifi = FormatoAudio.ORIGINAL, kbpsWifi = 0, formatoDatos = FormatoAudio.OPUS, kbpsDatos = 96)
        assertEquals(emptyMap<String, String>(), Subsonic.parametrosCalidad(c, wifi = true))
        assertEquals(mapOf("format" to "opus", "maxBitRate" to "96"), Subsonic.parametrosCalidad(c, wifi = false))
    }

    @Test fun configuradoNecesitaUsuarioYUnaDireccion() {
        assertFalse(MusicaConfig().configurado)
        assertFalse(MusicaConfig(urlLocal = "http://nas").configurado)
        assertTrue(MusicaConfig(urlExterna = "https://x.es", usuario = "dani").configurado)
    }
}
