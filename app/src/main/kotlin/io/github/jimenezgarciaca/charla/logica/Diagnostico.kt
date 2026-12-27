package io.github.jimenezgarciaca.charla.logica

import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Registro en memoria para diagnosticar la verificación, la sincronización y los tiempos de
 * carga. Solo guarda estados, códigos, duraciones y número de mensajes: nunca identificadores, claves ni
 * contenido. Se pierde al cerrar la app y se comparte desde la propia app.
 */
object Diagnostico {
    private const val MAXIMO = 200
    private val formato = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private val lineas = ArrayDeque<String>()

    @Synchronized
    fun anotar(texto: String, hora: LocalTime = LocalTime.now()) {
        val linea = "${formato.format(hora)} $texto"
        if (lineas.lastOrNull()?.substringAfter(' ') == texto) return
        lineas.addLast(linea)
        while (lineas.size > MAXIMO) lineas.removeFirst()
    }

    @Synchronized
    fun texto(): String = lineas.joinToString("\n")

    @Synchronized
    fun vaciar() = lineas.clear()

    /** Recorta textos que vienen del otro extremo (motivos de cancelación). */
    fun recortar(texto: String, maximo: Int = 80): String =
        texto.replace(Regex("[\\r\\n]+"), " ").let { if (it.length > maximo) it.take(maximo) + "…" else it }
}
