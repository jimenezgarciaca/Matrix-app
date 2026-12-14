package io.github.jimenezgarciaca.charla.logica

/** Estado de un mensaje propio: recibido por el servidor o leído por los demás. */
enum class EstadoEnvio { ENVIADO, LEIDO }

/**
 * Posición (0 = mensaje más reciente) hasta la que han leído todos los demás miembros, a partir de la posición de la
 * confirmación de lectura de cada uno. Una posición null es una confirmación que no está entre lo cargado (más
 * antigua) o que no existe: entonces nada de lo cargado lo han leído todos. Sin otros miembros, null.
 */
fun leidoPorTodosHasta(posiciones: List<Int?>): Int? {
    if (posiciones.isEmpty() || posiciones.any { it == null }) return null
    return posiciones.filterNotNull().max()
}

/** Un mensaje propio en la posición [indice] está leído si todos han leído hasta él o más allá. */
fun estadoEnvio(indice: Int, leidoHasta: Int?): EstadoEnvio =
    if (leidoHasta != null && leidoHasta <= indice) EstadoEnvio.LEIDO else EstadoEnvio.ENVIADO
