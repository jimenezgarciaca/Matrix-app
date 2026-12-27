package io.github.jimenezgarciaca.charla.logica

/** Estado de la conexión que se muestra al usuario. */
enum class EstadoConexion { CONECTADO, SIN_RED, SIN_SERVIDOR }

/** Sin red tiene prioridad; con red, el servidor se da por inaccesible si la sincronización lleva un rato fallando. */
fun estadoConexion(hayRed: Boolean, falloSostenido: Boolean): EstadoConexion = when {
    !hayRed -> EstadoConexion.SIN_RED
    falloSostenido -> EstadoConexion.SIN_SERVIDOR
    else -> EstadoConexion.CONECTADO
}

/** Texto del aviso de conexión, o null si no hay que mostrarlo. [pendientes] son los mensajes propios sin enviar. */
fun textoConexion(estado: EstadoConexion, pendientes: Int): String? {
    val base = when (estado) {
        EstadoConexion.CONECTADO -> return null
        EstadoConexion.SIN_RED -> "Sin conexión a internet"
        EstadoConexion.SIN_SERVIDOR -> "Sin conexión con el servidor. Reintentando…"
    }
    return when {
        pendientes == 1 -> "$base · 1 mensaje sin enviar"
        pendientes > 1 -> "$base · $pendientes mensajes sin enviar"
        else -> base
    }
}
