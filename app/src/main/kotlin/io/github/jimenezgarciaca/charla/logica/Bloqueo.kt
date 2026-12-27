package io.github.jimenezgarciaca.charla.logica

/** Tiempo fuera de la app tras el que se vuelve a pedir el desbloqueo. */
const val ESPERA_BLOQUEO_MS = 60_000L

/**
 * Si hay que bloquear al volver a la pantalla. [salida]: momento (reloj monótono) en que se salió, null si la app
 * acaba de arrancar. Sin bloqueo de pantalla en el móvil no se bloquea: no habría forma de desbloquear.
 */
fun hayQueBloquear(ahora: Long, salida: Long?, hayCredencial: Boolean): Boolean {
    if (!hayCredencial) return false
    if (salida == null) return true
    return ahora - salida >= ESPERA_BLOQUEO_MS
}
