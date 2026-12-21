package es.dagarin.mementos

import es.dagarin.mementos.playback.tituloCoche
import org.junit.Test
import org.junit.Assert.assertEquals

class TituloCocheTest {
    @Test fun quitaElNombreDelPodcastDelante() {
        assertEquals("14x16 | El universo es la habitación de un adolescente", tituloCoche("Nadie Sabe Nada | 14x16 | El universo es la habitación de un adolescente", "Nadie Sabe Nada"))
        assertEquals("Episodio 5", tituloCoche("Binarios - Episodio 5", "Binarios"))
        assertEquals("Hola", tituloCoche("nadie sabe nada: Hola", "Nadie Sabe Nada"))
    }
    @Test fun noTocaLoQueNoLlevaElNombreDelante() {
        assertEquals("El universo | Nadie Sabe Nada", tituloCoche("El universo | Nadie Sabe Nada", "Nadie Sabe Nada"))
        assertEquals("Nadie Sabe Nada", tituloCoche("Nadie Sabe Nada", "Nadie Sabe Nada"))
        assertEquals("Título", tituloCoche("Título", ""))
    }
}
