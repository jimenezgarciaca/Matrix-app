package io.github.jimenezgarciaca.charla.datos

import android.content.Context
import android.util.Log
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import de.connect2x.sqlitenity.encrypted.driver.EncryptedSQLiteDriver
import de.connect2x.sqlitenity.encrypted.driver.EncryptionKey
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.store.TimelineEvent
import de.connect2x.trixnity.client.store.eventId
import de.connect2x.trixnity.client.store.isEncrypted
import de.connect2x.trixnity.client.store.isReplacing
import de.connect2x.trixnity.client.store.originTimestamp
import de.connect2x.trixnity.client.store.relatesTo
import de.connect2x.trixnity.client.store.roomId
import de.connect2x.trixnity.client.store.sender
import de.connect2x.trixnity.core.model.EventId
import de.connect2x.trixnity.core.model.RoomId
import de.connect2x.trixnity.core.model.events.ClientEvent
import de.connect2x.trixnity.core.model.events.m.RelatesTo
import de.connect2x.trixnity.core.model.events.RedactedRoomEventContent
import de.connect2x.trixnity.core.model.events.m.room.RedactionEventContent
import de.connect2x.trixnity.core.model.events.m.room.RoomMessageEventContent
import io.github.jimenezgarciaca.charla.logica.palabrasConsulta
import io.github.jimenezgarciaca.charla.logica.patronLike
import io.github.jimenezgarciaca.charla.logica.plegar
import io.github.jimenezgarciaca.charla.logica.quitarCitaHeredada
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Mensaje encontrado por el buscador. */
data class Resultado(val sala: RoomId, val evento: EventId, val fecha: Long, val autor: String, val texto: String)

/** Descarga del historial de una sala para el buscador. */
data class Descarga(val mensajes: Int, val hasta: Long?, val activa: Boolean, val completa: Boolean)

/**
 * Índice local de mensajes para el buscador. Va en su propia base de datos, cifrada con sqlitenity con la misma
 * clave que la de Trixnity, y se borra al cerrar sesión. Guarda el texto plano de los mensajes de texto y el nombre
 * de los archivos; las imágenes y los adjuntos no se indexan.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object Indice {
    private const val TAG = "Charla"
    private const val BD = "busqueda.db"
    private const val MAX_RESULTADOS = 200

    // Una sola conexión, usada siempre desde el mismo hilo.
    private val hilo = Dispatchers.IO.limitedParallelism(1)
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var conexion: SQLiteConnection? = null
    private var escucha: Job? = null
    private val descargasEnCurso = mutableMapOf<RoomId, Job>()

    private val _descargas = MutableStateFlow<Map<RoomId, Descarga>>(emptyMap())
    val descargas: StateFlow<Map<RoomId, Descarga>> = _descargas.asStateFlow()

    /** Cambia cada vez que se añaden mensajes, para refrescar búsquedas abiertas. */
    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    private fun abrir(app: Context): SQLiteConnection {
        conexion?.let { return it }
        val c = EncryptedSQLiteDriver(EncryptionKey(ClaveBaseDatos.obtener(app)))
            .open(app.getDatabasePath(BD).apply { parentFile?.mkdirs() }.absolutePath)
        c.execSQL(
            "CREATE TABLE IF NOT EXISTS mensajes (sala TEXT NOT NULL, evento TEXT NOT NULL, fecha INTEGER NOT NULL, " +
                "autor TEXT NOT NULL, texto TEXT NOT NULL, plegado TEXT NOT NULL, PRIMARY KEY (sala, evento))",
        )
        c.execSQL("CREATE INDEX IF NOT EXISTS mensajes_fecha ON mensajes (sala, fecha)")
        c.execSQL("CREATE TABLE IF NOT EXISTS completas (sala TEXT PRIMARY KEY NOT NULL)")
        conexion = c
        return c
    }

    /** Texto que se indexa de un evento, o null si no se indexa. */
    fun textoIndexable(e: TimelineEvent): String? {
        if (e.event !is ClientEvent.RoomEvent.MessageEvent<*> || e.isReplacing) return null
        val c = e.content?.getOrNull() as? RoomMessageEventContent ?: return null
        val texto = when (c) {
            is RoomMessageEventContent.FileBased.Image -> return null
            is RoomMessageEventContent.FileBased -> c.fileName ?: c.body
            else -> if (c.relatesTo?.replyTo != null || e.relatesTo?.replyTo != null) quitarCitaHeredada(c.body) else c.body
        }
        return texto.trim().take(4000).ifEmpty { null }
    }

    /** Si [e] es la edición de un mensaje, el mensaje editado y su texto nuevo. */
    fun edicion(e: TimelineEvent): Pair<EventId, String>? {
        if (!e.isReplacing) return null
        val c = e.content?.getOrNull() as? RoomMessageEventContent ?: return null
        val rel = (c.relatesTo ?: e.relatesTo) as? RelatesTo.Replace ?: return null
        val nuevo = (rel.newContent as? RoomMessageEventContent)?.body ?: c.body.removePrefix("* ")
        return rel.eventId to nuevo.trim().take(4000)
    }

    /** Mensaje eliminado: el propio evento si ya llega vacío, o el que señala una orden de borrado. */
    private fun borrado(e: TimelineEvent): EventId? = when (val c = e.content?.getOrNull() ?: e.event.content) {
        is RedactionEventContent -> c.redacts
        is RedactedRoomEventContent -> e.eventId
        else -> null
    }

    // Lo ya escrito desde que arrancó la app (evento y huella del texto), para no repetirlo en cada cambio de la lista.
    private val escritos = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /** Añade (o actualiza) los mensajes indexables de [eventos]; las ediciones cambian el texto del original. */
    suspend fun guardar(context: Context, eventos: List<TimelineEvent>) = withContext(Dispatchers.Default) {
        val filas = eventos.mapNotNull { e -> textoIndexable(e)?.let { e to it } }
            .filter { (e, texto) -> escritos[e.eventId.full] != texto.hashCode() }
        val ediciones = eventos.filter { !escritos.containsKey(it.eventId.full) }
            .mapNotNull { e -> edicion(e)?.let { e to it } }
        val borrados = eventos.mapNotNull { e -> borrado(e)?.let { e.roomId.full to it.full } }
        if (filas.isEmpty() && ediciones.isEmpty() && borrados.isEmpty()) return@withContext
        val app = context.applicationContext
        withContext(hilo) {
            runCatching {
                val c = abrir(app)
                c.execSQL("BEGIN")
                try {
                    c.prepare("INSERT OR REPLACE INTO mensajes (sala, evento, fecha, autor, texto, plegado) VALUES (?, ?, ?, ?, ?, ?)").use { s ->
                        for ((e, texto) in filas) {
                            s.bindText(1, e.roomId.full)
                            s.bindText(2, e.eventId.full)
                            s.bindLong(3, e.originTimestamp)
                            s.bindText(4, e.sender.full)
                            s.bindText(5, texto)
                            s.bindText(6, plegar(texto))
                            s.step()
                            s.reset()
                        }
                    }
                    c.prepare("UPDATE mensajes SET texto = ?, plegado = ? WHERE sala = ? AND evento = ? AND autor = ?").use { s ->
                        for ((e, cambio) in ediciones) {
                            val (evento, texto) = cambio
                            s.bindText(1, texto)
                            s.bindText(2, plegar(texto))
                            s.bindText(3, e.roomId.full)
                            s.bindText(4, evento.full)
                            // Solo vale la edición de quien escribió el mensaje, como en la conversación.
                            s.bindText(5, e.sender.full)
                            s.step()
                            s.reset()
                        }
                    }
                    c.prepare("DELETE FROM mensajes WHERE sala = ? AND evento = ?").use { s ->
                        for ((sala, evento) in borrados) {
                            s.bindText(1, sala)
                            s.bindText(2, evento)
                            s.step()
                            s.reset()
                        }
                    }
                    c.execSQL("COMMIT")
                    for ((_, evento) in borrados) escritos.remove(evento)
                    for ((e, texto) in filas) escritos[e.eventId.full] = texto.hashCode()
                    // Una edición solo se da por hecha si su original ya estaba en el índice.
                    for ((e, cambio) in ediciones) if (escritos.containsKey(cambio.first.full)) escritos[e.eventId.full] = 0
                } catch (t: Throwable) {
                    c.execSQL("ROLLBACK")
                    throw t
                }
            }.onFailure { Log.w(TAG, "No se pudo actualizar el índice: ${it.javaClass.simpleName}") }
        }
        _version.update { it + 1 }
    }

    /** Busca todas las palabras de [consulta] (sin tildes ni mayúsculas), en una sala o en todas. */
    suspend fun buscar(context: Context, consulta: String, sala: RoomId?): List<Resultado> {
        val palabras = palabrasConsulta(consulta)
        if (palabras.isEmpty() || palabras.all { it.length < 2 }) return emptyList()
        val app = context.applicationContext
        return withContext(hilo) {
            runCatching {
                val condiciones = buildList {
                    if (sala != null) add("sala = ?")
                    palabras.forEach { _ -> add("plegado LIKE ? ESCAPE '\\'") }
                }
                val sql = "SELECT sala, evento, fecha, autor, texto FROM mensajes WHERE " +
                    condiciones.joinToString(" AND ") + " ORDER BY fecha DESC LIMIT $MAX_RESULTADOS"
                abrir(app).prepare(sql).use { s ->
                    var i = 1
                    if (sala != null) s.bindText(i++, sala.full)
                    palabras.forEach { s.bindText(i++, patronLike(it)) }
                    buildList {
                        while (s.step()) {
                            add(Resultado(RoomId(s.getText(0)), EventId(s.getText(1)), s.getLong(2), s.getText(3), s.getText(4)))
                        }
                    }
                }
            }.onFailure { Log.w(TAG, "No se pudo buscar: ${it.javaClass.simpleName}") }.getOrDefault(emptyList())
        }
    }

    /** Fecha del mensaje más antiguo indexado de la sala y si ya se descargó todo su historial. */
    suspend fun cobertura(context: Context, sala: RoomId): Pair<Long?, Boolean> {
        val app = context.applicationContext
        return withContext(hilo) {
            runCatching {
                val c = abrir(app)
                val desde = c.prepare("SELECT MIN(fecha) FROM mensajes WHERE sala = ?").use { s ->
                    s.bindText(1, sala.full)
                    if (s.step() && !s.isNull(0)) s.getLong(0) else null
                }
                val completa = c.prepare("SELECT 1 FROM completas WHERE sala = ?").use { s ->
                    s.bindText(1, sala.full)
                    s.step()
                }
                desde to completa
            }.getOrDefault(null to false)
        }
    }

    private suspend fun marcarCompleta(app: Context, sala: RoomId) = withContext(hilo) {
        runCatching {
            abrir(app).prepare("INSERT OR REPLACE INTO completas (sala) VALUES (?)").use { s ->
                s.bindText(1, sala.full)
                s.step()
            }
        }
    }

    /** Indexa cada mensaje nuevo que llega por la sincronización mientras haya sesión. */
    fun escuchar(context: Context, cliente: MatrixClient) {
        val app = context.applicationContext
        escucha?.cancel()
        escucha = ambito.launch {
            cliente.room.getTimelineEventsFromNowOn(decryptionTimeout = 30.seconds).collect { guardar(app, listOf(it)) }
        }
    }

    /**
     * Recorre el historial de la sala hacia atrás, desde el último mensaje, pidiendo al servidor lo que falte y
     * descifrándolo con las claves disponibles. Se puede cancelar.
     */
    fun descargarHistorial(context: Context, cliente: MatrixClient, sala: RoomId) {
        val app = context.applicationContext
        if (descargasEnCurso[sala]?.isActive == true) return
        descargasEnCurso[sala] = ambito.launch {
            var contados = 0
            var hasta: Long? = null
            fun informar(activa: Boolean, completa: Boolean) =
                _descargas.update { it + (sala to Descarga(contados, hasta, activa, completa)) }
            informar(activa = true, completa = false)
            var completa = false
            try {
                val inicio = cliente.room.getById(sala).first()?.lastEventId ?: return@launch
                val lote = mutableListOf<TimelineEvent>()
                cliente.room.getTimelineEvents(sala, inicio) {
                    fetchSize = 100
                    decryptionTimeout = 10.seconds
                }.map { flujo ->
                    // En paralelo y en orden: un mensaje sin clave no detiene a los demás.
                    async { withTimeoutOrNull(15.seconds) { flujo.first { !it.isEncrypted || it.content != null } } }
                }.buffer(32).collect { pendiente ->
                    val e = pendiente.await()
                    if (e != null) {
                        lote += e
                        contados++
                        hasta = e.originTimestamp
                    }
                    if (lote.size >= 50) {
                        guardar(app, lote.toList())
                        lote.clear()
                        informar(activa = true, completa = false)
                    }
                }
                guardar(app, lote)
                completa = true
                marcarCompleta(app, sala)
            } catch (t: Exception) {
                if (t !is kotlinx.coroutines.CancellationException) Log.w(TAG, "Descarga de historial interrumpida: ${t.javaClass.simpleName}")
            } finally {
                informar(activa = false, completa = completa)
                _version.update { it + 1 }
            }
        }
    }

    fun cancelarDescarga(sala: RoomId) {
        descargasEnCurso.remove(sala)?.cancel()
    }

    /** Al cerrar sesión: se para todo y se borra el índice. */
    suspend fun borrar(context: Context) {
        escucha?.cancel()
        escucha = null
        descargasEnCurso.values.forEach { it.cancel() }
        descargasEnCurso.clear()
        _descargas.value = emptyMap()
        withContext(hilo) {
            runCatching { conexion?.close() }
            conexion = null
            escritos.clear()
            context.applicationContext.deleteDatabase(BD)
        }
    }
}
