package io.github.jimenezgarciaca.charla.datos

import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.room.message.MessageBuilder
import de.connect2x.trixnity.client.room.message.mentions
import de.connect2x.trixnity.client.room.message.reply
import de.connect2x.trixnity.client.room.message.replace
import de.connect2x.trixnity.client.room.message.text
import de.connect2x.trixnity.client.store.TimelineEvent
import de.connect2x.trixnity.client.store.sender
import de.connect2x.trixnity.core.model.EventId
import de.connect2x.trixnity.core.model.RoomId
import de.connect2x.trixnity.core.model.UserId
import de.connect2x.trixnity.core.model.events.m.RelationType
import io.github.jimenezgarciaca.charla.logica.FORMATO_HTML
import io.github.jimenezgarciaca.charla.logica.Mencion
import io.github.jimenezgarciaca.charla.logica.prepararSaliente
import de.connect2x.trixnity.client.room.message.react
import de.connect2x.trixnity.core.MatrixServerException
import io.github.jimenezgarciaca.charla.logica.Diagnostico
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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
        ambito.launch { borrar(cliente, sala, reaccion) }
    }

    private val _eliminando = MutableStateFlow<Set<EventId>>(emptySet())
    /** Mensajes cuyo borrado está en curso. Tras borrarse siguen aquí: desaparecen de la conversación al sincronizar. */
    val eliminando: StateFlow<Set<EventId>> = _eliminando.asStateFlow()

    /**
     * Elimina para todos un mensaje propio y sus ediciones: cada edición es un evento aparte que lleva el texto, y
     * borrar solo el original la dejaría en el servidor. Primero el original, para que no reaparezca su texto anterior.
     */
    fun eliminar(cliente: MatrixClient, sala: RoomId, mensaje: EventId, avisar: (String) -> Unit) {
        _eliminando.update { it + mensaje }
        ambito.launch {
            // Antes de borrar: al procesar el borrado, Trixnity olvida qué ediciones tenía el mensaje.
            val ediciones = runCatching { edicionesPropias(cliente, sala, mensaje) }.getOrDefault(emptyList())
            when (borrar(cliente, sala, mensaje)) {
                Borrado.HECHO -> {
                    val quedan = ediciones.count { borrar(cliente, sala, it) != Borrado.HECHO }
                    if (quedan > 0) avisar("Mensaje eliminado, pero alguna de sus ediciones sigue en el servidor")
                }
                Borrado.RECHAZADO -> {
                    _eliminando.update { it - mensaje }
                    avisar("El servidor no ha permitido eliminar el mensaje")
                }
                Borrado.SIN_CONEXION -> {
                    _eliminando.update { it - mensaje }
                    avisar("No se ha podido eliminar: sin conexión con el servidor")
                }
            }
        }
    }

    private enum class Borrado { HECHO, RECHAZADO, SIN_CONEXION }

    /**
     * Borra un evento con la petición de borrado de Matrix (`/redact`). La cola de envío de Trixnity lo manda como un
     * mensaje más (`/send`), y Synapse no lo acepta en salas anteriores a la versión 11.
     */
    private suspend fun borrar(cliente: MatrixClient, sala: RoomId, evento: EventId): Borrado {
        // El mismo identificador en cada intento: si el primero llegó, el servidor no lo repite.
        val envio = UUID.randomUUID().toString()
        repeat(3) { intento ->
            if (intento > 0) delay(2_000L * intento)
            val error = withTimeoutOrNull(15_000) {
                val r = cliente.api.room.redactEvent(roomId = sala, eventId = evento, reason = null, txnId = envio)
                if (r.isSuccess) return@withTimeoutOrNull null to true
                r.exceptionOrNull() to false
            }
            if (error?.second == true) return Borrado.HECHO
            val codigo = (error?.first as? MatrixServerException)?.statusCode?.value
            Diagnostico.anotar("Borrado no realizado (${codigo ?: "sin respuesta"})")
            // Un rechazo no cambia por insistir; un límite de peticiones o un fallo del servidor, sí puede.
            if (codigo != null && codigo != 429 && codigo < 500) return Borrado.RECHAZADO
            if (codigo != null && intento == 2) return Borrado.RECHAZADO
        }
        return Borrado.SIN_CONEXION
    }

    private suspend fun edicionesPropias(cliente: MatrixClient, sala: RoomId, mensaje: EventId): List<EventId> {
        val ids = withTimeoutOrNull(2_000) {
            cliente.room.getTimelineEventRelations(sala, mensaje, RelationType.Replace).first()
        }?.keys.orEmpty()
        return ids.filter { id ->
            withTimeoutOrNull(2_000) { cliente.room.getTimelineEvent(sala, id).filterNotNull().first() }?.sender == cliente.userId
        }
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
