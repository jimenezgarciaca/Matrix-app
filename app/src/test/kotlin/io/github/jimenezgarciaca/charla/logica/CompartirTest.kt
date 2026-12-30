package io.github.jimenezgarciaca.charla.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompartirTest {
    private val paquete = "io.github.jimenezgarciaca.charla"

    @Test
    fun soloContenidoDeOtrasApps() {
        assertTrue(origenPermitido("content", "media", paquete))
        assertTrue(origenPermitido("content", "10@com.ejemplo.fotos", paquete))
        assertFalse(origenPermitido("file", null, paquete))
        assertFalse(origenPermitido("content", null, paquete))
        assertFalse(origenPermitido("content", "$paquete.archivos", paquete))
        assertFalse(origenPermitido("content", "0@$paquete.archivos", paquete))
        assertFalse(origenPermitido("content", "IO.github.jimenezgarciaca.charla.archivos", paquete))
    }

    @Test
    fun lasFotosSeDistinguenDeOtrasImagenes() {
        assertTrue(esFoto("image/jpeg"))
        assertTrue(esFoto("IMAGE/PNG"))
        assertFalse(esFoto("image/gif"))
        assertFalse(esFoto("image/x-adobe-dng"))
        assertFalse(esFoto(null))
    }

    @Test
    fun resumen() {
        assertEquals("1 foto", resumenAdjuntos(1, emptyList()))
        assertEquals("informe.pdf", resumenAdjuntos(0, listOf("informe.pdf")))
        assertEquals("2 archivos", resumenAdjuntos(0, listOf("a.pdf", "b.pdf")))
        assertEquals("3 fotos y 1 archivo", resumenAdjuntos(3, listOf("a.pdf")))
    }

    @Test
    fun elTextoCompartidoNoBorraLoEscrito() {
        assertEquals("https://example.com", unirTexto("  ", "https://example.com"))
        assertEquals("Mira\nhttps://example.com", unirTexto("Mira ", "https://example.com"))
    }
}
