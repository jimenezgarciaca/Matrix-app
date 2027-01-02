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
        assertEquals("facturafdp.exe", nombreSeguro("factura\u202Efdp.exe"))
    }

    @Test
    fun enlaceCuyoTextoMuestraOtroSitio() {
        assertTrue(enlaceEnganoso("https://banco.example", "https://otro.example/entrar"))
        assertTrue(enlaceEnganoso("banco.example/clientes", "https://otro.example"))
        assertFalse(enlaceEnganoso("www.banco.example", "https://banco.example/x"))
        assertFalse(enlaceEnganoso("pincha aquí", "https://otro.example"))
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

class MensajesTest {
    @Test
    fun textoSinFormatoNoGeneraHtml() {
        val s = prepararSaliente("Hola, mira https://example.com/a.", emptyList())
        assertNull(s.html)
        assertEquals("Hola, mira https://example.com/a.", s.cuerpo)
    }

    @Test
    fun negritaCursivaYEnlace() {
        val s = prepararSaliente("**ya** está *hecho* y _bien_, ver [carta](https://example.com/c)", emptyList())
        assertEquals(
            "<strong>ya</strong> está <em>hecho</em> y <em>bien</em>, ver <a href=\"https://example.com/c\">carta</a>",
            s.html,
        )
    }

    @Test
    fun seEscapaElHtmlDelUsuario() {
        val s = prepararSaliente("**<script>** & \"x\"", emptyList())
        assertEquals("<strong>&lt;script&gt;</strong> &amp; &quot;x&quot;", s.html)
    }

    @Test
    fun noSeTomanComoCursivaLosGuionesDeUnaPalabra() {
        assertNull(prepararSaliente("nombre_de_fichero y 2*3*4", emptyList()).html)
    }

    @Test
    fun mencionesConEnlaceYUsuarios() {
        val s = prepararSaliente("Se lo digo a Marta y a Martín", listOf(Mencion("Marta", "@marta:example.com")))
        assertEquals(setOf("@marta:example.com"), s.mencionados)
        assertEquals("Se lo digo a <a href=\"https://matrix.to/#/@marta:example.com\">Marta</a> y a Martín", s.html)
        val borrada = prepararSaliente("Ya no la menciono", listOf(Mencion("Marta", "@marta:example.com")))
        assertNull(borrada.html)
        assertTrue(borrada.mencionados.isEmpty())
    }

    @Test
    fun saltosDeLineaEnElHtml() {
        assertEquals("<strong>a</strong><br>b", prepararSaliente("**a**\nb", emptyList()).html)
    }

    @Test
    fun htmlRecibidoSinCitaNiImagenes() {
        assertEquals("<b>hola</b>", prepararHtmlRecibido("<mx-reply><blockquote>x</blockquote></mx-reply><img src=\"mxc://a/b\"><b>hola</b>"))
        assertNull(prepararHtmlRecibido("<mx-reply>solo cita</mx-reply>"))
        assertNull(prepararHtmlRecibido("x".repeat(30_000)))
    }

    @Test
    fun enlacesDeMencionYAbribles() {
        assertEquals("@ana:example.com", usuarioDeEnlace("https://matrix.to/#/%40ana%3Aexample.com"))
        assertEquals("@ana:example.com", usuarioDeEnlace("https://matrix.to/#/@ana:example.com"))
        assertNull(usuarioDeEnlace("https://matrix.to/#/!sala:example.com"))
        assertTrue(enlaceAbrible("https://example.com"))
        assertTrue(enlaceAbrible("mailto:a@example.com"))
        assertFalse(enlaceAbrible("javascript:alert(1)"))
        assertFalse(enlaceAbrible("http://example.com"))
    }

    @Test
    fun consultaEInsercionDeMencion() {
        assertEquals(13 to "Ma", consultaMencion("Se lo digo a @Ma", 16))
        assertNull(consultaMencion("correo@example.com", 18))
        assertEquals(0 to "", consultaMencion("@", 1))
        val (texto, cursor) = insertarMencion("Hola @Ma, qué tal", 8, 5, "Marta")
        assertEquals("Hola Marta , qué tal", texto)
        assertEquals(11, cursor)
    }

    @Test
    fun busquedaPlegadaYPatron() {
        assertEquals("cancion reunion", plegar("Canción REUNIÓN"))
        assertEquals(listOf("reunion", "lunes"), palabrasConsulta("  Reunión  lunes "))
        assertEquals("%50\\%\\_a\\\\b%", patronLike("50%_a\\b"))
    }

    @Test
    fun fragmentoConCoincidencia() {
        val (t, r) = fragmento("El restaurante del puerto cierra los lunes", listOf("puerto"))
        assertEquals("El restaurante del puerto cierra los lunes", t)
        assertEquals("puerto", t.substring(r!!.first, r.last + 1))
        val largo = "a ".repeat(100) + "objetivo" + " b".repeat(100)
        val (t2, r2) = fragmento(largo, listOf("objetivo"), ancho = 40)
        assertTrue(t2.startsWith("…") && t2.endsWith("…"))
        assertEquals("objetivo", t2.substring(r2!!.first, r2.last + 1))
    }

    @Test
    fun direccionesSoloHttps() {
        val d = direcciones("ver https://example.com/x, y http://example.org")
        assertEquals(1, d.size)
        assertEquals("https://example.com/x", d[0].second)
    }
}

class EliminadosTest {
    @Test
    fun soloLosMensajesSeMuestranComoEliminados() {
        assertTrue(eraMensaje("m.room.message"))
        assertTrue(eraMensaje("m.room.encrypted"))
        assertFalse(eraMensaje("m.reaction"))
    }
}

class LecturaTest {
    @Test
    fun leidoPorTodosEsElLectorMasAtrasado() {
        assertEquals(3, leidoPorTodosHasta(listOf(0, 3, 1)))
        assertNull(leidoPorTodosHasta(listOf(0, null)))
        assertNull(leidoPorTodosHasta(emptyList()))
    }

    @Test
    fun estadoDeUnMensajePropio() {
        assertEquals(EstadoEnvio.LEIDO, estadoEnvio(3, 3))
        assertEquals(EstadoEnvio.LEIDO, estadoEnvio(5, 3))
        assertEquals(EstadoEnvio.ENVIADO, estadoEnvio(2, 3))
        assertEquals(EstadoEnvio.ENVIADO, estadoEnvio(0, null))
    }
}

class ConexionTest {
    @Test
    fun estadoYTextoDelAviso() {
        assertEquals(EstadoConexion.SIN_RED, estadoConexion(hayRed = false, falloSostenido = true))
        assertEquals(EstadoConexion.SIN_SERVIDOR, estadoConexion(hayRed = true, falloSostenido = true))
        assertEquals(EstadoConexion.CONECTADO, estadoConexion(hayRed = true, falloSostenido = false))
        assertNull(textoConexion(EstadoConexion.CONECTADO, 3))
        assertEquals("Sin conexión a internet", textoConexion(EstadoConexion.SIN_RED, 0))
        assertEquals("Sin conexión a internet · 1 mensaje sin enviar", textoConexion(EstadoConexion.SIN_RED, 1))
        assertEquals("Sin conexión con el servidor. Reintentando… · 2 mensajes sin enviar", textoConexion(EstadoConexion.SIN_SERVIDOR, 2))
    }
}

class ActualizacionTest {
    @Test
    fun modoGuardadoYValorPorDefecto() {
        assertEquals(Actualizacion.AL_MOMENTO, Actualizacion.de("al_momento"))
        assertEquals(Actualizacion.PERIODICA, Actualizacion.de(null))
        assertEquals(Actualizacion.PERIODICA, Actualizacion.de("otra"))
    }

    @Test
    fun soloSeRetieneElProcesadorSiHayEventos() {
        assertEquals(2_000L, milisDespierto(200))
        assertEquals(20_000L, milisDespierto(1024))
    }

    @Test
    fun conexionMuertaTrasNoventaSegundos() {
        assertFalse(conexionMuerta(ultimaRespuesta = 0, ahora = 60_000))
        assertTrue(conexionMuerta(ultimaRespuesta = 0, ahora = 91_000))
    }

    @Test
    fun laSalaAbiertaNoAvisaYRetiraSuNotificacion() {
        val d = decidirAvisos(mapOf("!a" to setOf("1"), "!b" to setOf("2")), emptySet(), activas = setOf("!a"), abierta = "!a")
        assertEquals(mapOf("!b" to true), d.mostrar)
        assertEquals(setOf("!a"), d.quitar)
    }
}

class ReaccionesTest {
    @Test
    fun agrupaOrdenaYMarcaLaPropia() {
        val r = resumirReacciones(
            mapOf(
                "❤️" to listOf("@b:example.com" to "\$2"),
                "👍" to listOf("@a:example.com" to "\$1", "@yo:example.com" to "\$3"),
                "  " to listOf("@c:example.com" to "\$4"),
            ),
            "@yo:example.com",
        )
        assertEquals(listOf("👍", "❤️"), r.map { it.clave })
        assertEquals(2, r[0].cuenta)
        assertEquals("\$3", r[0].mia)
        assertNull(r[1].mia)
    }

    @Test
    fun recortaSinPartirCaracteres() {
        assertNull(recortarClave("   "))
        assertEquals("ok", recortarClave(" ok\n"))
        val largo = "a".repeat(23) + "😀😀"
        val c = recortarClave(largo)!!
        assertTrue(c.endsWith("…"))
        assertFalse(Character.isHighSurrogate(c[c.length - 2]))
    }

    @Test
    fun tocarPoneORetira() {
        val actuales = listOf(Reaccion("👍", 2, "\$9"), Reaccion("❤️", 1, null))
        assertEquals(AccionReaccion.Retirar("\$9"), accionReaccion("👍", actuales))
        assertEquals(AccionReaccion.Poner("❤️"), accionReaccion("❤️", actuales))
        assertEquals(AccionReaccion.Poner("😂"), accionReaccion("😂", actuales))
    }
}

class BloqueoTest {
    @Test
    fun cuandoSeBloquea() {
        assertTrue(hayQueBloquear(ahora = 1_000, salida = null, hayCredencial = true))
        assertFalse(hayQueBloquear(ahora = 1_000, salida = null, hayCredencial = false))
        assertFalse(hayQueBloquear(ahora = 60_000, salida = 1_000, hayCredencial = true))
        assertTrue(hayQueBloquear(ahora = 61_000, salida = 1_000, hayCredencial = true))
    }
}
