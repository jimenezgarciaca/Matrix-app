package io.github.jimenezgarciaca.charla.datos

import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.room.message.reply
import de.connect2x.trixnity.client.room.message.text
import de.connect2x.trixnity.client.store.TimelineEvent
import de.connect2x.trixnity.core.model.RoomId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Última lista de eventos mostrada en cada sala, solo en memoria. Sirve para que una conversación ya abierta
 * aparezca completa al volver a ella, mientras Trixnity vuelve a leer la base de datos.
 * Se pierde si Android cierra el proceso; no se escribe en disco.
 */
object Conversaciones {
    private const val SALAS = 20
    private val guardadas = object : LinkedHashMap<RoomId, List<TimelineEvent>>(SALAS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<RoomId, List<TimelineEvent>>?) = size > SALAS
    }

    @Synchronized
    fun guardada(sala: RoomId): List<TimelineEvent> = guardadas[sala].orEmpty()

    @Synchronized
    fun guardar(sala: RoomId, eventos: List<TimelineEvent>) {
        if (eventos.isNotEmpty()) guardadas[sala] = eventos
    }

    @Synchronized
    fun vaciar() = guardadas.clear()

    // El envío no depende de la pantalla: si se sale de la conversación, el mensaje sigue su curso.
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun enviarTexto(cliente: MatrixClient, sala: RoomId, cuerpo: String, citado: TimelineEvent?) {
        ambito.launch {
            val conCita = citado != null && runCatching {
                cliente.room.sendMessage(sala) {
                    text(cuerpo)
                    reply(citado)
                }
            }.isSuccess
            // Si no se puede preparar la cita (mensaje citado no disponible), el texto se envía sin ella.
            if (!conCita) cliente.room.sendMessage(sala) { text(cuerpo) }
        }
    }
}
