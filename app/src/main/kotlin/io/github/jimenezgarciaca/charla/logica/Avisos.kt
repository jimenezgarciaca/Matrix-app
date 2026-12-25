package io.github.jimenezgarciaca.charla.logica

/**
 * Qué hacer con las notificaciones del sistema tras una sincronización.
 *
 * - [mostrar]: salas cuya notificación se publica o actualiza; el valor dice si debe sonar.
 * - [quitar]: salas cuya notificación hay que retirar (ya no tienen mensajes pendientes).
 */
data class DecisionAvisos(val mostrar: Map<String, Boolean>, val quitar: Set<String>)

/**
 * @param pendientes identificadores de notificación de Trixnity pendientes, por sala.
 * @param vistos identificadores ya avisados en ejecuciones anteriores.
 * @param activas salas con notificación visible ahora en el sistema.
 * @param abierta sala que se está viendo en pantalla: no se avisa y se retira lo que tuviera.
 *
 * Una sala suena si tiene algún mensaje no avisado. Si no tiene nada nuevo y su
 * notificación ya no está visible, el usuario la descartó: no se vuelve a publicar.
 */
fun decidirAvisos(
    pendientes: Map<String, Set<String>>,
    vistos: Set<String>,
    activas: Set<String>,
    abierta: String? = null,
): DecisionAvisos {
    val mostrar = mutableMapOf<String, Boolean>()
    for ((sala, ids) in pendientes) {
        if (ids.isEmpty() || sala == abierta) continue
        val hayNuevos = (ids - vistos).isNotEmpty()
        if (hayNuevos) mostrar[sala] = true
        else if (sala in activas) mostrar[sala] = false
    }
    val conPendientes = pendientes.filterValues { it.isNotEmpty() }.keys - setOfNotNull(abierta)
    return DecisionAvisos(mostrar, activas - conPendientes)
}

/** Identificador de sala válido para abrirla desde una notificación. */
fun esIdSala(texto: String?): Boolean =
    texto != null && texto.length in 3..255 && texto.startsWith("!") && texto.none { it.isWhitespace() }
