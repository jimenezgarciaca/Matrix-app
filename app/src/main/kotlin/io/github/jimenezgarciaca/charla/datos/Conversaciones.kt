package io.github.jimenezgarciaca.charla.datos

import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.room.message.MessageBuilder
import de.connect2x.trixnity.client.room.message.mentions
import de.connect2x.trixnity.client.room.message.reply
import de.connect2x.trixnity.client.room.message.replace
import de.connect2x.trixnity.client.room.message.text
import de.connect2x.trixnity.client.store.TimelineEvent
import de.connect2x.trixnity.core.model.EventId
import de.connect2x.trixnity.core.model.RoomId
import de.connect2x.trixnity.core.model.UserId
import io.github.jimenezgarciaca.charla.logica.FORMATO_HTML
import io.github.jimenezgarciaca.charla.logica.Mencion
import io.github.jimenezgarciaca.charla.logica.prepararSaliente
import de.connect2x.trixnity.client.room.message.react
import de.connect2x.trixnity.client.room.message.redact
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

    /** Pone una reacción a [evento]. Va por la cola de envío de Trixnity: sin conexión, sale al volver. */
    fun reaccionar(cliente: MatrixClient, sala: RoomId, evento: EventId, clave: String) {
        ambito.launch { runCatching { cliente.room.sendMessage(sala) { react(evento, clave) } } }
    }

    /** Retira una reacción propia borrando su evento. */
    fun retirarReaccion(cliente: MatrixClient, sala: RoomId, reaccion: EventId) {
        ambito.launch { runCatching { cliente.room.sendMessage(sala) { redact(reaccion) } } }
    }

    /** Sustituye el texto de un mensaje propio ya enviado (edición), con su formato y menciones. */
    fun editarTexto(cliente: MatrixClient, sala: RoomId, original: EventId, texto: String, menciones: List<Mencion>) {
        val m = prepararSaliente(texto, menciones)
        ambito.launch {
            runCatching {
                cliente.room.sendMessage(sala) {
                    if (m.html != null) text(m.cuerpo, format = FORMATO_HTML, formattedBody = m.html) else text(m.cuerpo)
                    if (m.mencionados.isNotEmpty()) mentions(m.mencionados.map { UserId(it) }.toSet())
                    replace(original)
                }
            }
        }
    }

    /** Envía el texto con su formato y menciones (ver [prepararSaliente]) y, si hay, la cita. */
    fun enviarTexto(cliente: MatrixClient, sala: RoomId, texto: String, menciones: List<Mencion>, citado: TimelineEvent?) {
        val m = prepararSaliente(texto, menciones)
        val contenido: MessageBuilder.() -> Unit = {
            if (m.html != null) text(m.cuerpo, format = FORMATO_HTML, formattedBody = m.html) else text(m.cuerpo)
            if (m.mencionados.isNotEmpty()) mentions(m.mencionados.map { UserId(it) }.toSet())
        }
        ambito.launch {
            val conCita = citado != null && runCatching {
                cliente.room.sendMessage(sala) {
                    contenido()
                    reply(citado)
                }
            }.isSuccess
            // Si no se puede preparar la cita (mensaje citado no disponible), el texto se envía sin ella.
            if (!conCita) cliente.room.sendMessage(sala) { contenido() }
        }
    }
}
