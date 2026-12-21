package es.dagarin.mementos

import es.dagarin.mementos.data.Avisos
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AvisosHoraTest {
    private val z = ZoneId.of("Europe/Madrid")
    private fun horas(ms: Long) = ms / 3_600_000.0

    @Test fun hoyAunqueFaltenHoras() {
        val ahora = ZonedDateTime.of(2026, 12, 21, 7, 30, 0, 0, z)
        assertEquals(1.5, horas(Avisos.milisHastaLaProxima(9, ahora)), 0.001)
    }

    @Test fun mananaSiLaHoraYaPaso() {
        val ahora = ZonedDateTime.of(2026, 12, 21, 21, 0, 0, 0, z)
        assertEquals(12.0, horas(Avisos.milisHastaLaProxima(9, ahora)), 0.001)
    }
}
