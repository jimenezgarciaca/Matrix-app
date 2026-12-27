package io.github.jimenezgarciaca.charla.logica

/** Emojis del menú de pulsación larga. */
val REACCIONES_RAPIDAS = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

/** Pastillas que se muestran como mucho bajo un mensaje. */
const val MAX_PASTILLAS = 12

/** Largo máximo del texto de una reacción: puede ser cualquier texto, no solo un emoji. */
private const val MAX_CLAVE = 24

/** Una reacción agrupada: su texto, cuántos la han puesto y, si está la propia, el evento con el que retirarla. */
data class Reaccion(val clave: String, val cuenta: Int, val mia: String?)

/** Recorta el texto de una reacción sin partir un carácter; null si queda vacío. */
fun recortarClave(clave: String): String? {
    val limpia = clave.trim().filter { !it.isISOControl() }
    if (limpia.isEmpty()) return null
    if (limpia.length <= MAX_CLAVE) return limpia
    var fin = MAX_CLAVE
    if (Character.isHighSurrogate(limpia[fin - 1])) fin--
    return limpia.substring(0, fin) + "…"
}

/**
 * Agrupa las reacciones de un mensaje. [grupos]: por texto de la reacción, pares (usuario, evento), uno por usuario.
 * Orden: de más a menos veces; a igualdad, por texto. Las de texto vacío se descartan; las que quedan iguales tras
 * recortar se suman.
 */
fun resumirReacciones(grupos: Map<String, List<Pair<String, String>>>, yo: String): List<Reaccion> {
    val unidos = LinkedHashMap<String, MutableMap<String, String>>()
    for ((clave, pares) in grupos) {
        val c = recortarClave(clave) ?: continue
        val porUsuario = unidos.getOrPut(c) { LinkedHashMap() }
        for ((usuario, evento) in pares) porUsuario.putIfAbsent(usuario, evento)
    }
    return unidos.filterValues { it.isNotEmpty() }
        .map { (c, porUsuario) -> Reaccion(c, porUsuario.size, porUsuario[yo]) }
        .sortedWith(compareByDescending<Reaccion> { it.cuenta }.thenBy { it.clave })
        .take(MAX_PASTILLAS)
}

/** Qué hacer al tocar una reacción: retirar la propia si está; si no, ponerla. */
sealed interface AccionReaccion {
    data class Poner(val clave: String) : AccionReaccion
    data class Retirar(val evento: String) : AccionReaccion
}

fun accionReaccion(clave: String, actuales: List<Reaccion>): AccionReaccion {
    val mia = actuales.firstOrNull { it.clave == clave }?.mia
    return if (mia != null) AccionReaccion.Retirar(mia) else AccionReaccion.Poner(clave)
}
