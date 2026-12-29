package es.dagarin.mementos

import es.dagarin.mementos.data.Miniaturas
import org.junit.Assert.assertEquals
import org.junit.Test

class CaratulaClaveTest {
    @Test fun `la misma caratula en casa, fuera y a otro tamano`() {
        val casa = Miniaturas.clave("http://192.168.1.5:4533/rest/getCoverArt?u=a&t=1&s=2&id=al-7_abc&size=600")
        val fuera = Miniaturas.clave("https://musica.ejemplo.es/rest/getCoverArt?u=a&t=3&s=4&id=al-7_abc&size=400")
        assertEquals(casa, fuera)
        assertEquals("https://feed.es/a.jpg", Miniaturas.clave("https://feed.es/a.jpg"))
    }
}
