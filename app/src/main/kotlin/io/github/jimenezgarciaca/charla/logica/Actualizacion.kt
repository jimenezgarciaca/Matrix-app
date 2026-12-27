package io.github.jimenezgarciaca.charla.logica

/** Cómo se reciben los mensajes con la app fuera de pantalla. */
enum class Actualizacion(val clave: String) {
    /** Trabajo de WorkManager; 15 minutos es el mínimo de Android. */
    PERIODICA("periodica"),

    /** Servicio en primer plano con la sincronización siempre abierta. */
    AL_MOMENTO("al_momento"),
    ;

    companion object {
        fun de(clave: String?): Actualizacion = entries.firstOrNull { it.clave == clave } ?: PERIODICA
    }
}

/** Tamaño hasta el que una respuesta de sincronización se da por vacía (solo el testigo y contadores de claves). */
const val BYTES_RESPUESTA_VACIA = 512L

/** Cuánto se mantiene despierto el procesador tras una respuesta: lo justo para pedir la siguiente o para descifrar y avisar. */
fun milisDespierto(bytes: Long): Long = if (bytes > BYTES_RESPUESTA_VACIA) 20_000L else 2_000L

/** El servidor contesta cada 30 segundos aunque no haya nada: pasado este tiempo sin respuesta, la conexión se da por muerta. */
const val MILIS_SIN_RESPUESTA = 90_000L

fun conexionMuerta(ultimaRespuesta: Long, ahora: Long): Boolean = ahora - ultimaRespuesta > MILIS_SIN_RESPUESTA
