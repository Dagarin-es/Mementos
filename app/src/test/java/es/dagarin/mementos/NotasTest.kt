package es.dagarin.mementos

import es.dagarin.mementos.data.limpiarHtml
import org.junit.Assert.assertEquals
import org.junit.Test

class NotasTest {
    @Test fun etiquetasEscapadasVuelvenASerEtiquetas() {
        assertEquals("<span style=\"--x: eyJh==\">Hola</span>", limpiarHtml("&lt;span style=&quot;--x: eyJh==&quot;&gt;Hola&lt;/span&gt;"))
    }

    @Test fun losSignosSueltosSeQuedan() {
        assertEquals("2 &lt; 3 y 5 &gt; 4 <p>&lt;3</p>", limpiarHtml("2 &lt; 3 y 5 &gt; 4 <p>&lt;3</p>"))
    }
}
