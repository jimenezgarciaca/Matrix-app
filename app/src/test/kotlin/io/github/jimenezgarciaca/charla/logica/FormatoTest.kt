package io.github.jimenezgarciaca.charla.logica

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatoTest {
    private val madrid = ZoneId.of("Europe/Madrid")
    private val ahora = Instant.parse("2026-12-14T10:00:00Z") // lunes, 11:00 en Madrid

    @Test
    fun fechaDeHoyMuestraHora() {
        assertEquals("09:42", etiquetaFecha(Instant.parse("2026-12-14T08:42:00Z"), ahora, madrid))
    }

    @Test
    fun fechaDeAyer() {
        assertEquals("Ayer", etiquetaFecha(Instant.parse("2026-12-13T20:00:00Z"), ahora, madrid))
    }

    @Test
    fun fechaDeEstaSemanaMuestraDia() {
        val e = etiquetaFecha(Instant.parse("2026-12-10T12:00:00Z"), ahora, madrid)
        assertFalse(e.contains("."))
        assertTrue(e.isNotEmpty() && e.length <= 4)
    }

    @Test
    fun fechaAntiguaMuestraDiaYMes() {
        val e = etiquetaFecha(Instant.parse("2026-11-02T12:00:00Z"), ahora, madrid)
        assertTrue(e.startsWith("2 "))
        assertFalse(e.contains("2026"))
    }

    @Test
    fun fechaDeOtroAnioLlevaAnio() {
        assertTrue(etiquetaFecha(Instant.parse("2025-03-02T12:00:00Z"), ahora, madrid).endsWith("2025"))
    }

    @Test
    fun medianocheEnMadridCuentaComoHoy() {
        // 23:30 UTC del 13 es 00:30 del 14 en Madrid
        assertEquals("00:30", etiquetaFecha(Instant.parse("2026-12-13T23:30:00Z"), ahora, madrid))
    }

    @Test
    fun separadores() {
        val hoy = LocalDate.of(2026, 12, 14)
        assertEquals("Hoy", separadorDia(hoy, hoy))
        assertEquals("Ayer", separadorDia(hoy.minusDays(1), hoy))
        assertTrue(separadorDia(LocalDate.of(2024, 1, 5), hoy).endsWith("2024"))
    }

    @Test
    fun busquedaSinTildesNiMayusculas() {
        assertTrue(coincide("Lucía", "lucia"))
        assertTrue(coincide("Lista de la compra", "COMPRA lista"))
        assertFalse(coincide("Trabajo", "familia"))
        assertTrue(coincide("Cualquiera", "   "))
    }

    @Test
    fun iniciales() {
        assertEquals("L", inicial("lucía"))
        assertEquals("A", inicial("@ana:example.org"))
        assertEquals("?", inicial(""))
    }

    @Test
    fun parteLocalDeUsuario() {
        assertEquals("ana", parteLocal("@ana:example.org"))
    }

    @Test
    fun servidorSinEsquemaUsaHttps() {
        assertEquals(Servidor.Valido("https://matrix.example.org"), normalizarServidor(" matrix.example.org/ "))
        assertEquals(Servidor.Valido("https://example.org:8448"), normalizarServidor("https://example.org:8448"))
    }

    @Test
    fun servidorHttpSeRechaza() {
        assertTrue(normalizarServidor("http://example.org") is Servidor.Invalido)
        assertTrue(normalizarServidor("") is Servidor.Invalido)
        assertTrue(normalizarServidor("localhost") is Servidor.Invalido)
        assertTrue(normalizarServidor("mi servidor.org") is Servidor.Invalido)
    }

    @Test
    fun servidorDeducidoDelUsuario() {
        assertEquals("example.org", servidorDeUsuario("@ana:example.org"))
        assertNull(servidorDeUsuario("ana"))
    }

    @Test
    fun tablaSasCompleta() {
        assertEquals(64, NOMBRES_SAS.size)
        assertEquals("Perro", nombreSas(0))
        assertEquals("Chincheta", nombreSas(63))
        assertEquals("?", nombreSas(64))
    }
}

class DiagnosticoTest {
    @Test
    fun anotaSinRepetirYRecorta() {
        Diagnostico.vaciar()
        val hora = java.time.LocalTime.of(10, 0, 0)
        Diagnostico.anotar("Petición propia", hora)
        Diagnostico.anotar("Petición propia", hora)
        Diagnostico.anotar("Lista", hora)
        assertEquals("10:00:00.000 Petición propia\n10:00:00.000 Lista", Diagnostico.texto())
        assertEquals("abc…", Diagnostico.recortar("abcdef", 3))
        assertEquals("a b", Diagnostico.recortar("a\nb"))
    }

    @Test
    fun limitaElTamano() {
        Diagnostico.vaciar()
        repeat(250) { Diagnostico.anotar("línea $it") }
        assertEquals(200, Diagnostico.texto().lines().size)
        assertTrue(Diagnostico.texto().lines().last().endsWith("línea 249"))
    }
}

class EscalaTest {
    @Test
    fun ajustarConservaProporcion() {
        assertEquals(2560 to 1920, ajustar(4000, 3000, 2560))
        assertEquals(1440 to 2560, ajustar(3000, 5333, 2560))
        assertEquals(800 to 600, ajustar(800, 600, 2560))
    }

    @Test
    fun proporcionPorDefectoYLimitada() {
        assertEquals(4f / 3f, proporcion(null, 10))
        assertEquals(2.2f, proporcion(5000, 100))
        assertEquals(0.6f, proporcion(100, 5000))
        assertEquals(1.5f, proporcion(1500, 1000))
    }
}

class AvisosTest {
    @Test
    fun mensajeNuevoSuena() {
        val d = decidirAvisos(mapOf("!a" to setOf("1", "2")), vistos = setOf("1"), activas = emptySet())
        assertEquals(mapOf("!a" to true), d.mostrar)
        assertTrue(d.quitar.isEmpty())
    }

    @Test
    fun sinNovedadesSeActualizaEnSilencioSiSigueVisible() {
        val d = decidirAvisos(mapOf("!a" to setOf("1")), vistos = setOf("1"), activas = setOf("!a"))
        assertEquals(mapOf("!a" to false), d.mostrar)
    }

    @Test
    fun descartadaNoReaparece() {
        val d = decidirAvisos(mapOf("!a" to setOf("1")), vistos = setOf("1"), activas = emptySet())
        assertTrue(d.mostrar.isEmpty())
    }

    @Test
    fun leidaEnOtroDispositivoSeQuita() {
        val d = decidirAvisos(mapOf("!b" to setOf("9")), vistos = setOf("9"), activas = setOf("!a", "!b"))
        assertEquals(setOf("!a"), d.quitar)
        assertEquals(mapOf("!b" to false), d.mostrar)
    }

    @Test
    fun idDeSala() {
        assertTrue(esIdSala("!abc:example.org"))
        assertFalse(esIdSala("@ana:example.org"))
        assertFalse(esIdSala("! a"))
        assertFalse(esIdSala(null))
    }
}

class ConversacionTest {
    private data class M(val id: String, val texto: String?)

    private fun combinar(nuevos: List<M>, guardada: List<M>) =
        combinarConGuardada(nuevos, guardada, { it.id }) { n, g -> if (n.texto == null && g.texto != null) g else n }

    private val guardada = listOf(M("5", "e"), M("4", "d"), M("3", "c"), M("2", "b"), M("1", "a"))

    @Test
    fun sinGuardadaSeUsaLoNuevo() {
        assertEquals(listOf(M("1", "a")), combinar(listOf(M("1", "a")), emptyList()))
    }

    @Test
    fun alAbrirSeMuestraLoGuardado() {
        assertEquals(guardada, combinar(emptyList(), guardada))
    }

    @Test
    fun loNuevoSeCompletaConLaParteAntiguaDeLoGuardado() {
        val nuevos = listOf(M("6", "f"), M("5", "e"))
        assertEquals(listOf(M("6", "f")) + guardada, combinar(nuevos, guardada))
    }

    @Test
    fun unMensajeAunSinDescifrarConservaElTextoGuardado() {
        val nuevos = listOf(M("5", null), M("4", "d"))
        assertEquals(guardada, combinar(nuevos, guardada))
    }

    @Test
    fun sinEnlaceSeMantieneLoGuardadoHastaQueLoNuevoLoIguala() {
        val pocos = listOf(M("9", "i"), M("8", "h"))
        assertEquals(guardada, combinar(pocos, guardada))
        val muchos = (20 downTo 15).map { M("$it", "x") }
        assertEquals(muchos, combinar(muchos, guardada))
    }

    @Test
    fun quitaLaCitaHeredada() {
        assertEquals("Lo llevamos nosotros", quitarCitaHeredada("> <@ana:example.com> ¿Traéis el postre?\n> segunda línea\n\nLo llevamos nosotros"))
        assertEquals("Texto normal", quitarCitaHeredada("Texto normal"))
        assertEquals("> solo cita", quitarCitaHeredada("> solo cita"))
    }

    @Test
    fun extractoEnUnaLineaYRecortado() {
        assertEquals("uno dos tres", extractoCita("uno\n dos   tres "))
        assertEquals("abcd…", extractoCita("abcdefghij", 5))
    }

    @Test
    fun deslizarSoloHaciaLaDerechaYConTope() {
        assertEquals(0f, desplazamientoDeslizar(-30f, 64f, 96f), 0f)
        assertEquals(40f, desplazamientoDeslizar(40f, 64f, 96f), 0f)
        assertEquals(64f + 36f * 0.35f, desplazamientoDeslizar(100f, 64f, 96f), 0.001f)
        assertEquals(96f, desplazamientoDeslizar(1000f, 64f, 96f), 0f)
    }
}

class ArchivosTest {
    @Test
    fun nombreSeguroSoloUltimoSegmentoYSinReservados() {
        assertEquals("informe.pdf", nombreSeguro("../../datos/informe.pdf"))
        assertEquals("informe.pdf", nombreSeguro("C:\\x\\informe.pdf"))
        assertEquals("ab.txt", nombreSeguro("a\u0000b.txt"))
        assertEquals("archivo", nombreSeguro(".."))
        assertEquals("archivo", nombreSeguro(null))
        assertEquals("ab", nombreSeguro("a<>:\"|?*b"))
    }

    @Test
    fun nombreLargoConservaExtension() {
        val n = nombreSeguro("x".repeat(300) + ".docx")
        assertEquals(120, n.length)
        assertTrue(n.endsWith(".docx"))
    }

    @Test
    fun etiquetaYTamano() {
        assertEquals("PDF", etiquetaExtension("a.pdf"))
        assertEquals("", etiquetaExtension("sin_extension"))
        assertEquals("", etiquetaExtension("a.extensionlarga"))
        assertEquals("812 B", tamanoLegible(812))
        assertEquals("245 KB", tamanoLegible(245 * 1024))
        assertEquals("1,2 MB", tamanoLegible(1_258_291))
        assertEquals("18 MB", tamanoLegible(18L * 1024 * 1024 + 300_000))
    }

    @Test
    fun limiteEsElMenor() {
        assertEquals(MAX_ARCHIVO, limiteSubida(null))
        assertEquals(MAX_ARCHIVO, limiteSubida(0))
        assertEquals(10L, limiteSubida(10))
        assertEquals(MAX_ARCHIVO, limiteSubida(100L * 1024 * 1024))
    }

    @Test
    fun podaPorEdadYPorTamano() {
        val dia = 24L * 60 * 60 * 1000
        val ahora = 100 * dia
        val f = listOf(
            FicheroCache("viejo", ahora - 40 * dia, 10),
            FicheroCache("a", ahora - 5 * dia, 300),
            FicheroCache("b", ahora - 2 * dia, 300),
            FicheroCache("c", ahora - 1 * dia, 300),
        )
        assertEquals(listOf("viejo", "a"), seleccionarParaBorrar(f, ahora, 30 * dia, 700).map { it.nombre })
        assertEquals(listOf("viejo"), seleccionarParaBorrar(f, ahora, 30 * dia, 1000).map { it.nombre })
    }
}
