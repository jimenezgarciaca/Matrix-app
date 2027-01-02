package io.github.jimenezgarciaca.charla.logica

/**
 * Lista que se muestra al abrir una conversación.
 *
 * [nuevos] llega de Trixnity creciendo de uno en uno, del más reciente al más antiguo. [guardada] es lo que se
 * mostró la última vez. Mientras [nuevos] no alcanza lo guardado, se completa con la parte antigua de [guardada],
 * de modo que la pantalla no se vacía ni se rellena mensaje a mensaje. [preferir] decide, para un mismo mensaje,
 * qué versión usar (la nueva puede venir aún sin descifrar).
 */
fun <T> combinarConGuardada(
    nuevos: List<T>,
    guardada: List<T>,
    id: (T) -> String,
    preferir: (nuevo: T, guardado: T) -> T = { n, _ -> n },
): List<T> {
    if (guardada.isEmpty()) return nuevos
    if (nuevos.isEmpty()) return guardada
    val porId = guardada.associateBy(id)
    val actualizados = nuevos.map { n -> porId[id(n)]?.let { preferir(n, it) } ?: n }
    val corte = guardada.indexOfFirst { id(it) == id(nuevos.last()) }
    return when {
        corte >= 0 -> actualizados + guardada.drop(corte + 1)
        nuevos.size >= guardada.size -> actualizados
        // Han llegado muchos mensajes nuevos y Trixnity aún no ha enlazado con lo guardado.
        else -> guardada
    }
}

/**
 * Quita la cita que algunos clientes antiguos ponen al principio del texto de una respuesta
 * («> <@ana:example.com> texto original», una línea en blanco y la respuesta).
 */
fun quitarCitaHeredada(cuerpo: String): String {
    if (!cuerpo.startsWith(">")) return cuerpo
    val lineas = cuerpo.lines()
    var i = 0
    while (i < lineas.size && lineas[i].startsWith(">")) i++
    if (i < lineas.size && lineas[i].isBlank()) i++
    val resto = lineas.drop(i).joinToString("\n")
    return resto.ifBlank { cuerpo }
}

/** Un evento borrado de este tipo era un mensaje (y no, por ejemplo, una reacción retirada). */
fun eraMensaje(tipo: String): Boolean = tipo == "m.room.message" || tipo == "m.room.encrypted"

/** Texto de una línea para citar un mensaje. */
fun extractoCita(cuerpo: String, maximo: Int = 160): String {
    val plano = cuerpo.replace(Regex("\\s+"), " ").trim()
    return if (plano.length <= maximo) plano else plano.take(maximo - 1).trimEnd() + "…"
}

/** Cuánto hay que deslizar un mensaje (en dp) para responderlo, y el tope del desplazamiento. */
const val UMBRAL_RESPONDER_DP = 64f
const val TOPE_DESLIZAR_DP = 96f

/** Desplazamiento que se dibuja al deslizar: solo hacia la derecha, con freno pasado el umbral. */
fun desplazamientoDeslizar(arrastre: Float, umbral: Float, tope: Float): Float = when {
    arrastre <= 0f -> 0f
    arrastre <= umbral -> arrastre
    else -> (umbral + (arrastre - umbral) * 0.35f).coerceAtMost(tope)
}
