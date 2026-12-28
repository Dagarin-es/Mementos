package es.dagarin.mementos

import es.dagarin.mementos.data.Voz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VozTest {
    @Test fun entiendeElTipoYLimpiaElArranque() {
        assertEquals(Voz.Orden("nadie sabe nada", true, false), Voz.entender("el podcast Nadie Sabe Nada"))
        assertEquals(Voz.Orden("isaac hayes", false, true), Voz.entender("Música de Isaac Hayes en Mementos"))
        assertEquals(Voz.Orden("", false, true), Voz.entender("mi música"))
        assertEquals(Voz.Orden("", false, false), Voz.entender("Mementos"))
    }

    @Test fun eligeElQueMejorCasa() {
        val l = listOf("La ruina", "Nadie Sabe Nada", "Sabe")
        assertEquals("Sabe", Voz.elegir("sabe", l) { it })
        assertEquals("Nadie Sabe Nada", Voz.elegir("nadie sabe", l) { it })
        assertEquals("La ruina", Voz.elegir("la ruina hoy", l) { it })
        assertNull(Voz.elegir("otra cosa", l) { it })
    }
}
