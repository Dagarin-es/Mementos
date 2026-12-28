package es.dagarin.mementos

import es.dagarin.mementos.data.Casar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CasarTest {
    @Test fun casaAunqueSpotifyAnadaColetillas() {
        assertEquals(Casar.clave("Isaac Hayes", "Theme from Shaft"), Casar.clave("Isaac Hayes", "Theme From Shaft - Remastered 2009"))
        assertEquals(Casar.clave("Santana feat. Rob Thomas", "Smooth"), Casar.clave("Santana", "Smooth (feat. Rob Thomas)"))
        assertEquals(Casar.clave("Queen & David Bowie", "Under Pressure"), Casar.clave("Queen", "Under Pressure - Remastered"))
    }

    @Test fun segundaOportunidadPorDisco() {
        assertEquals(Casar.claveEnDisco("Shaft", "Theme from Shaft"), Casar.claveEnDisco("Shaft (Deluxe Edition)", "Theme From Shaft - Remastered 2009"))
    }

    @Test fun noConfundeTitulosDistintos() {
        assertNotEquals(Casar.clave("Queen", "The Game"), Casar.clave("Queen", "Play the Game"))
        assertNotEquals(Casar.clave("A", "Uno"), Casar.clave("A", "Uno - Dos"))
    }
}
