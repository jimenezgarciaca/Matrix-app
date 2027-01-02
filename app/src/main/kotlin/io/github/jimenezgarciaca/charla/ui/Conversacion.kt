package io.github.jimenezgarciaca.charla.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.height
import de.connect2x.trixnity.client.store.isFirst
import de.connect2x.trixnity.client.room.getTimelineEventReactionAggregation
import io.github.jimenezgarciaca.charla.datos.Bloqueo
import io.github.jimenezgarciaca.charla.logica.AccionReaccion
import io.github.jimenezgarciaca.charla.logica.accionReaccion
import io.github.jimenezgarciaca.charla.logica.resumirReacciones
import kotlinx.coroutines.flow.combine
import de.connect2x.trixnity.client.store.isReplaced
import de.connect2x.trixnity.clientserverapi.client.SyncState
import de.connect2x.trixnity.core.model.events.m.ReceiptType
import de.connect2x.trixnity.core.model.events.m.RelatesTo
import io.github.jimenezgarciaca.charla.logica.EstadoEnvio
import io.github.jimenezgarciaca.charla.logica.estadoEnvio
import io.github.jimenezgarciaca.charla.logica.leidoPorTodosHasta
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.foundation.border
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import de.connect2x.trixnity.client.user
import de.connect2x.trixnity.core.model.events.m.room.Membership
import io.github.jimenezgarciaca.charla.datos.Indice
import io.github.jimenezgarciaca.charla.logica.Mencion
import io.github.jimenezgarciaca.charla.logica.coincideMiembro
import io.github.jimenezgarciaca.charla.logica.consultaMencion
import io.github.jimenezgarciaca.charla.logica.insertarMencion
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.flatten
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.store.RoomOutboxMessage
import de.connect2x.trixnity.client.store.TimelineEvent
import de.connect2x.trixnity.client.store.eventId
import de.connect2x.trixnity.client.store.isEncrypted
import de.connect2x.trixnity.client.store.isReplacing
import de.connect2x.trixnity.client.store.originTimestamp
import de.connect2x.trixnity.client.store.relatesTo
import de.connect2x.trixnity.client.store.sender
import de.connect2x.trixnity.core.model.EventId
import de.connect2x.trixnity.core.model.RoomId
import de.connect2x.trixnity.core.model.events.ClientEvent
import de.connect2x.trixnity.core.model.events.m.room.RedactionEventContent
import de.connect2x.trixnity.core.model.events.m.room.RoomMessageEventContent
import io.github.jimenezgarciaca.charla.datos.Archivos
import io.github.jimenezgarciaca.charla.datos.Avisos
import io.github.jimenezgarciaca.charla.datos.Conversaciones
import io.github.jimenezgarciaca.charla.datos.Imagenes
import io.github.jimenezgarciaca.charla.datos.Sesion
import io.github.jimenezgarciaca.charla.logica.Diagnostico
import android.os.SystemClock
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.flow.first
import io.github.jimenezgarciaca.charla.logica.TOPE_DESLIZAR_DP
import io.github.jimenezgarciaca.charla.logica.UMBRAL_RESPONDER_DP
import io.github.jimenezgarciaca.charla.logica.combinarConGuardada
import io.github.jimenezgarciaca.charla.logica.etiquetaExtension
import io.github.jimenezgarciaca.charla.logica.tamanoLegible
import io.github.jimenezgarciaca.charla.logica.unirTexto
import io.github.jimenezgarciaca.charla.logica.desplazamientoDeslizar
import io.github.jimenezgarciaca.charla.logica.extractoCita
import io.github.jimenezgarciaca.charla.logica.horaMensaje
import io.github.jimenezgarciaca.charla.logica.parteLocal
import io.github.jimenezgarciaca.charla.logica.proporcion
import io.github.jimenezgarciaca.charla.logica.quitarCitaHeredada
import io.github.jimenezgarciaca.charla.logica.separadorDia
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import io.github.jimenezgarciaca.charla.logica.enLista
import io.github.jimenezgarciaca.charla.logica.esperaPintura
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val PAGINA = 40
private const val PAGINA_SALTO = 200
private const val MAX_SALTO = 5000

/** Texto de los mensajes: algo más compacto que bodyLarge (interlineado 21 en vez de 24, sin espaciado extra). */
@Composable
private fun estiloMensaje(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(lineHeight = 21.sp, letterSpacing = 0.1.sp)

/** El mensaje es un texto o imagen que se muestra (no reacciones, ediciones ni mensajes borrados). */
private fun seMuestra(e: TimelineEvent): Boolean {
    if (e.event !is ClientEvent.RoomEvent.MessageEvent<*> || e.isReplacing) return false
    val c = e.content ?: return true // aún cifrado
    return c.isFailure || c.getOrNull() is RoomMessageEventContent
}

/** Identificador del mensaje al que responde [e], si responde a alguno. */
private fun idRespuesta(e: TimelineEvent): EventId? =
    e.relatesTo?.replyTo?.eventId
        ?: (e.content?.getOrNull() as? RoomMessageEventContent)?.relatesTo?.replyTo?.eventId

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun PantallaConversacion(
    cliente: MatrixClient,
    sesion: Sesion,
    idSala: RoomId,
    onVolver: () -> Unit,
    onAbrirImagen: (EventId) -> Unit,
    saltarA: EventId? = null,
) {
    val sala by remember(idSala) { cliente.room.getById(idSala) }.collectAsState(null)
    val maximo = remember(idSala) { MutableStateFlow(PAGINA) }
    // Lo mostrado la última vez que se abrió esta sala: aparece al instante mientras Trixnity relee la base de datos.
    val guardada = remember(idSala) { Conversaciones.guardada(idSala) }
    val eventos by remember(idSala) {
        // Al llegar un mensaje Trixnity vuelve a entregar la lista desde el principio: se completa con lo ya mostrado.
        var mostrada = guardada
        cliente.room.getLastTimelineEvents(idSala) { fetchSize = PAGINA.toLong() }
            .enLista(maximo)
            .transformLatest { nuevos ->
                val listos = nuevos.takeWhile { !it.isEncrypted || it.content != null }.size
                delay(esperaPintura(mostrada.isNotEmpty(), nuevos.size, listos))
                emit(nuevos)
            }
            .conflate()
            .transform { nuevos ->
                mostrada = combinarConGuardada(nuevos, mostrada, { it.eventId.full }) { n, g -> if (n.content == null && g.content != null) g else n }
                emit(mostrada)
                delay(50)
            }
            .flowOn(Dispatchers.Default)
    }.collectAsState(guardada)
    LaunchedEffect(idSala, eventos) { Conversaciones.guardar(idSala, eventos) }
    // Lo cargado en pantalla también entra en el índice del buscador.
    val contexto = LocalContext.current
    LaunchedEffect(idSala, eventos) { Indice.guardar(contexto, eventos) }

    val mensajes = remember(eventos) { eventos.filter(::seMuestra) }
    // Tiempo hasta ver los primeros mensajes, para el informe.
    val apertura = remember(idSala) { SystemClock.elapsedRealtime() }
    LaunchedEffect(idSala, mensajes.isNotEmpty()) {
        if (mensajes.isNotEmpty()) {
            val origen = if (guardada.isEmpty()) "en frío" else "desde memoria"
            Diagnostico.anotar("Conversación $origen en ${SystemClock.elapsedRealtime() - apertura} ms (${mensajes.size})")
        }
    }
    val lista = rememberLazyListState()
    // «Al final» = el último mensaje a la vista, como mucho desplazado 48 dp. Se mira la posición y no solo el índice
    // porque una imagen ocupa casi la pantalla: dos mensajes más arriba ya puede ser estar leyendo el historial.
    val umbralFinal = with(LocalDensity.current) { 48.dp.roundToPx() }
    val lejosDelFinal by remember {
        derivedStateOf { lista.firstVisibleItemIndex > 0 || lista.firstVisibleItemScrollOffset > umbralFinal }
    }
    // Al llegar un mensaje nuevo se baja hasta él si se estaba al final o si se acaba de enviar desde aquí. La lista
    // conserva la posición del mensaje que estaba abajo del todo; si ese mensaje sigue abajo del todo, se estaba al
    // final. Los mensajes propios enviados desde otro dispositivo (o en una sala con uno mismo) no cuentan como
    // enviados desde aquí.
    val masReciente = mensajes.firstOrNull()
    var anteriorMasReciente by remember(idSala) { mutableStateOf<EventId?>(null) }
    var bajarAlPropio by remember(idSala) { mutableStateOf(false) }
    LaunchedEffect(masReciente?.eventId) {
        val nuevo = masReciente ?: return@LaunchedEffect
        val previo = anteriorMasReciente
        anteriorMasReciente = nuevo.eventId
        if (previo == null) return@LaunchedEffect
        val posPrevio = mensajes.indexOfFirst { it.eventId == previo }
        val estabaAlFinal = posPrevio >= 0 && (
            lista.firstVisibleItemIndex < posPrevio ||
                (lista.firstVisibleItemIndex == posPrevio && lista.firstVisibleItemScrollOffset <= umbralFinal)
            )
        val enviadoAqui = bajarAlPropio && nuevo.sender == cliente.userId
        if (enviadoAqui) bajarAlPropio = false
        if (enviadoAqui || estabaAlFinal) lista.animateScrollToItem(0)
    }
    val ambito = rememberCoroutineScope()
    var campo by rememberSaveable(idSala, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    val menciones = remember(idSala) { mutableStateListOf<Mencion>() }
    var buscando by rememberSaveable(idSala) { mutableStateOf(false) }
    var consultaBusqueda by rememberSaveable(idSala) { mutableStateOf("") }
    var objetivo by remember(idSala, saltarA) { mutableStateOf(saltarA) }
    var resaltado by remember(idSala) { mutableStateOf<EventId?>(null) }
    var respondiendo by remember(idSala) { mutableStateOf<TimelineEvent?>(null) }
    var editando by remember(idSala) { mutableStateOf<TimelineEvent?>(null) }
    val foco = remember { FocusRequester() }
    val teclado = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val enviandoImagenes by Imagenes.enviando.collectAsState()
    // Lo compartido desde otra app con esta conversación: el texto pasa al campo y los adjuntos esperan a «Enviar».
    val recibido by sesion.compartido.collectAsState()
    val compartido = recibido?.takeIf { it.sala == idSala.full }
    LaunchedEffect(compartido) {
        val c = compartido ?: return@LaunchedEffect
        if (c.texto.isNotEmpty()) {
            val texto = unirTexto(campo.text, c.texto)
            campo = TextFieldValue(texto, TextRange(texto.length))
        }
        sesion.compartido.value = if (c.adjuntos.isEmpty()) null else c.copy(texto = "")
    }
    val descargas by Archivos.descargas.collectAsState()
    var aviso by remember { mutableStateOf<String?>(null) }
    var menuAdjuntar by remember { mutableStateOf(false) }
    var porGuardar by remember { mutableStateOf<Pair<String, RoomMessageEventContent.FileBased>?>(null) }
    // Archivos propios aún sin enviar del todo, con su progreso de subida.
    val pendientes by remember(idSala) { cliente.room.getOutbox(idSala).flatten() }.collectAsState(emptyList())
    // Mensajes con el borrado en la cola de envío: se ven atenuados hasta que el servidor lo confirma.
    var porEliminar by remember(idSala) { mutableStateOf<TimelineEvent?>(null) }
    val eliminando = pendientes.filter { it.sendError == null }.mapNotNull { (it.content as? RedactionEventContent)?.redacts }.toSet()
    val borradosFallidos = pendientes.filter { it.sendError != null && it.content is RedactionEventContent }
    LaunchedEffect(borradosFallidos.map { it.transactionId }) {
        for (fallido in borradosFallidos) {
            val evento = (fallido.content as? RedactionEventContent)?.redacts
            if (mensajes.any { it.eventId == evento }) aviso = "No se ha podido eliminar el mensaje"
            // Fuera de la cola: se puede volver a intentar y el aviso no se repite.
            runCatching { cliente.room.cancelSendMessage(idSala, fallido.transactionId) }
        }
    }
    DisposableEffect(idSala) {
        sesion.salaAbierta = idSala
        onDispose { if (sesion.salaAbierta == idSala) sesion.salaAbierta = null }
    }
    // Al abrir la sala y al volver a la app con ella abierta.
    // A la vista: en pantalla y sin bloquear.
    val aLaVista = remember(sesion) { combine(sesion.enPantalla, Bloqueo.bloqueada) { v, b -> v && !b } }
    LaunchedEffect(idSala) { aLaVista.collect { if (it) Avisos.quitar(context, idSala) } }
    BackHandler(enabled = respondiendo != null) { respondiendo = null }
    BackHandler(enabled = buscando) { buscando = false }
    BackHandler(enabled = editando != null) {
        editando = null
        campo = TextFieldValue("")
        menciones.clear()
    }

    // Miembros para las sugerencias de menciones.
    LaunchedEffect(idSala) { runCatching { cliente.user.loadMembers(idSala, wait = false) } }
    val miembros by remember(idSala) {
        cliente.user.getAll(idSala).flatten().map { m -> m.values.filterNotNull().filter { it.event.content.membership == Membership.JOIN } }
    }.collectAsState(emptyList())
    val consultaArroba = consultaMencion(campo.text, campo.selection.start)
    val sugeridos = if (consultaArroba == null) emptyList() else miembros
        .filter { it.userId != cliente.userId && coincideMiembro(it.name, it.userId.full, consultaArroba.second) }
        .sortedBy { it.name.lowercase() }
        .take(5)

    // Marcas de leído: hasta dónde han leído todos los demás miembros (confirmaciones m.read).
    val recibos by remember(idSala) { cliente.user.getAllReceipts(idSala).flatten() }.collectAsState(emptyMap())
    val posicion = remember(eventos) { eventos.withIndex().associate { it.value.eventId to it.index } }
    val otros = miembros.filter { it.userId != cliente.userId }
    val leidoHasta = leidoPorTodosHasta(otros.map { m -> recibos[m.userId]?.receipts?.get(ReceiptType.Read)?.eventId?.let { posicion[it] } })
    // Mensajes editados: los que tienen una edición entre lo cargado o la traen del servidor.
    val editados = remember(eventos) {
        eventos.filter { it.isReplacing }.mapNotNull { (it.relatesTo as? RelatesTo.Replace)?.eventId }.toSet()
    }

    // Indicador de carga: sincronización inicial o reconexión, salto a un mensaje e historial pedido al servidor.
    val estadoSync by cliente.syncState.collectAsState()
    val maximoActual by maximo.collectAsState()
    var atascado by remember(idSala) { mutableStateOf(false) }
    LaunchedEffect(idSala, eventos.size, maximoActual) {
        atascado = false
        delay(20_000)
        atascado = true
    }
    val faltaHistorial = eventos.lastOrNull()?.isFirst != true && eventos.size < maximoActual
    val cargando = estadoSync == SyncState.INITIAL_SYNC || estadoSync == SyncState.TIMEOUT || estadoSync == SyncState.ERROR ||
        objetivo != null || (faltaHistorial && !atascado)

    // Ir a un mensaje (desde el buscador): se carga más historial hasta encontrarlo.
    var inicioSalto by remember(idSala) { mutableStateOf(0L) }
    LaunchedEffect(objetivo) { if (objetivo != null) inicioSalto = SystemClock.elapsedRealtime() }
    LaunchedEffect(objetivo, eventos.size) {
        val obj = objetivo ?: return@LaunchedEffect
        val indice = mensajes.indexOfFirst { it.eventId == obj }
        if (indice >= 0) {
            lista.scrollToItem(indice)
            Diagnostico.anotar("Salto a un mensaje en ${SystemClock.elapsedRealtime() - inicioSalto} ms (${eventos.size} cargados)")
            resaltado = obj
            objetivo = null
            return@LaunchedEffect
        }
        if (maximo.value >= MAX_SALTO) {
            aviso = "El mensaje está demasiado atrás en el historial"
            objetivo = null
            return@LaunchedEffect
        }
        if (eventos.size >= maximo.value) {
            maximo.value += PAGINA_SALTO
            return@LaunchedEffect
        }
        delay(5000)
        aviso = "No se ha encontrado el mensaje"
        objetivo = null
    }
    LaunchedEffect(resaltado) {
        if (resaltado != null) {
            delay(2500)
            resaltado = null
        }
    }
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) Imagenes.enviar(context, cliente, idSala, uri) { aviso = it }
    }
    val selectorArchivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) Archivos.enviar(context, cliente, idSala, uri) { aviso = it }
    }
    val selectorDestino = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val p = porGuardar
        porGuardar = null
        if (uri != null && p != null) Archivos.guardar(context, cliente, p.first, p.second, uri) { aviso = it }
    }

    // Más historial al acercarse al principio de lo cargado.
    LaunchedEffect(lista, eventos.size) {
        snapshotFlow { lista.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { ultimo -> if (ultimo >= mensajes.size - 5 && eventos.size >= maximo.value) maximo.value += PAGINA }
    }

    // Marca como leído el último mensaje mostrado.
    val ultimoId = mensajes.firstOrNull()?.eventId
    LaunchedEffect(ultimoId) {
        if (ultimoId == null) return@LaunchedEffect
        // Con el servicio activo llegan mensajes con la app fuera de pantalla o bloqueada: no se marcan como leídos hasta verlos.
        aLaVista.first { it }
        runCatching { cliente.api.room.setReadMarkers(idSala, fullyRead = ultimoId, read = ultimoId) }
    }

    val nombre = sala?.let { nombreSala(cliente, it) } ?: ""
    val zona = ZoneId.systemDefault()
    val hoy = LocalDate.now(zona)
    val anchoMaximo = (LocalConfiguration.current.screenWidthDp * 0.85f).dp

    porEliminar?.let { e ->
        ConfirmarEliminar(onCerrar = { porEliminar = null }) {
            aviso = null
            if (respondiendo?.eventId == e.eventId) respondiendo = null
            if (editando?.eventId == e.eventId) {
                editando = null
                campo = TextFieldValue("")
                menciones.clear()
            }
            Conversaciones.eliminar(cliente, idSala, e.eventId)
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (buscando) {
                CabeceraBusqueda(consultaBusqueda, { consultaBusqueda = it }, onCerrar = { buscando = false }, modifier = Modifier.weight(1f))
                return@Row
            }
            IconButton(onClick = onVolver) { Icon(Iconos.Volver, contentDescription = "Volver") }
            Avatar(nombre, 40.dp)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(nombre, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (sala?.encrypted == true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Iconos.Candado, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Cifrada", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            IconButton(onClick = { consultaBusqueda = ""; buscando = true }) {
                Icon(Iconos.Buscar, contentDescription = "Buscar en la conversación")
            }
        }

        AvisoConexion(cliente, pendientes.count { it.sentAt == null && it.content is RoomMessageEventContent })

        if (buscando) {
            PanelBusqueda(
                cliente = cliente,
                idSala = idSala,
                consulta = consultaBusqueda,
                onElegir = { evento ->
                    buscando = false
                    aviso = null
                    objetivo = evento
                },
                modifier = Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
            )
            return@Column
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(
            state = lista,
            reverseLayout = true,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        ) {
            items(mensajes.size, key = { mensajes[it].eventId.full }) { i ->
                val e = mensajes[i]
                val anterior = mensajes.getOrNull(i + 1) // más antiguo
                val dia = Instant.ofEpochMilli(e.originTimestamp).atZone(zona).toLocalDate()
                val diaAnterior = anterior?.let { Instant.ofEpochMilli(it.originTimestamp).atZone(zona).toLocalDate() }
                val primeroDelGrupo = anterior == null || anterior.sender != e.sender || diaAnterior != dia
                Column {
                    if (diaAnterior != dia) SeparadorDia(separadorDia(dia, hoy))
                    Burbuja(
                        cliente = cliente,
                        idSala = idSala,
                        evento = e,
                        propio = e.sender == cliente.userId,
                        mostrarAutor = primeroDelGrupo && sala?.isDirect != true,
                        separado = primeroDelGrupo,
                        hora = horaMensaje(Instant.ofEpochMilli(e.originTimestamp), zona),
                        anchoMaximo = anchoMaximo,
                        onAbrirImagen = onAbrirImagen,
                        descarga = descargas[e.eventId.full],
                        descargando = descargas.containsKey(e.eventId.full),
                        onAbrirArchivo = { c ->
                            aviso = null
                            Archivos.abrir(context, cliente, e.eventId.full, c) { aviso = it }
                        },
                        onGuardarArchivo = { c ->
                            aviso = null
                            porGuardar = e.eventId.full to c
                            selectorDestino.launch(Archivos.nombreDe(c))
                        },
                        onResponder = {
                            respondiendo = e
                            foco.requestFocus()
                            teclado?.show()
                        },
                        onIrACita = { id ->
                            val indice = mensajes.indexOfFirst { it.eventId == id }
                            if (indice >= 0) ambito.launch { lista.animateScrollToItem(indice) } else objetivo = id
                        },
                        resaltado = resaltado == e.eventId,
                        estado = if (e.sender == cliente.userId) estadoEnvio(posicion[e.eventId] ?: 0, leidoHasta) else null,
                        editado = e.eventId in editados || e.isReplaced,
                        onEditar = if (e.sender == cliente.userId) {
                            {
                                val c = e.content?.getOrNull() as? RoomMessageEventContent
                                if (c != null) {
                                    respondiendo = null
                                    editando = e
                                    val texto = c.body
                                    campo = TextFieldValue(texto, TextRange(texto.length))
                                    menciones.clear()
                                    c.mentions?.users?.forEach { u ->
                                        miembros.firstOrNull { it.userId == u }?.let { m -> menciones += Mencion(m.name, u.full) }
                                    }
                                    foco.requestFocus()
                                    teclado?.show()
                                }
                            }
                        } else null,
                        onEliminar = if (e.sender == cliente.userId && e.eventId !in eliminando) ({ porEliminar = e }) else null,
                        eliminando = e.eventId in eliminando,
                    )
                }
            }
        }

            if (cargando) {
                LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp).align(Alignment.TopCenter))
            }
            // Botón para volver al último mensaje cuando se ha subido por el historial.
            if (lejosDelFinal) {
                SmallFloatingActionButton(
                    onClick = { ambito.launch { lista.animateScrollToItem(0) } },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 12.dp),
                ) { Icon(Iconos.Abajo, contentDescription = "Ir al último mensaje") }
            }
        }

        if (objetivo != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text("Buscando el mensaje en el historial…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (enviandoImagenes > 0) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text("Enviando imagen…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        pendientes.filter { it.sentAt == null && it.content is RoomMessageEventContent.FileBased }.forEach { pendiente ->
            EnvioEnCurso(pendiente)
        }
        aviso?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        if (compartido != null && compartido.adjuntos.isNotEmpty()) {
            BarraCompartido(compartido) { sesion.compartido.value = null }
        }
        respondiendo?.let { citado ->
            BarraRespuesta(cliente, idSala, citado) { respondiendo = null }
        }
        editando?.let { original ->
            BarraEdicion(original) {
                editando = null
                campo = TextFieldValue("")
                menciones.clear()
            }
        }
        if (consultaArroba != null) {
            SugerenciasMencion(sugeridos) { m ->
                val (nuevo, cursor) = insertarMencion(campo.text, campo.selection.start, consultaArroba.first, m.name)
                campo = TextFieldValue(nuevo, TextRange(cursor))
                menciones += Mencion(m.name, m.userId.full)
            }
        }
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box {
                IconButton(
                    onClick = { aviso = null; menuAdjuntar = true },
                    modifier = Modifier.size(48.dp),
                ) { Icon(Iconos.Clip, contentDescription = "Adjuntar") }
                DropdownMenu(
                    expanded = menuAdjuntar && !conBloqueo(),
                    onDismissRequest = { menuAdjuntar = false },
                    shape = RoundedCornerShape(20.dp),
                ) {
                    OpcionAdjuntar(Iconos.Imagen, "Foto", "Galería del móvil") {
                        menuAdjuntar = false
                        selector.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    OpcionAdjuntar(Iconos.Documento, "Archivo", "PDF, Word… hasta 50 MB") {
                        menuAdjuntar = false
                        selectorArchivo.launch(arrayOf("*/*"))
                    }
                }
            }
            TextField(
                value = campo,
                onValueChange = { campo = it },
                placeholder = { Text("Mensaje") },
                maxLines = 5,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Default),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f).focusRequester(foco),
            )
            FilledIconButton(
                onClick = {
                    val cuerpo = campo.text.trim()
                    if (compartido != null && editando == null) {
                        sesion.compartido.value = null
                        aviso = null
                        bajarAlPropio = true
                        Archivos.enviarVarios(context, cliente, idSala, compartido.adjuntos) { aviso = it }
                    }
                    if (cuerpo.isNotEmpty()) {
                        campo = TextFieldValue("")
                        val original = editando
                        if (original != null) {
                            editando = null
                            Conversaciones.editarTexto(cliente, idSala, original.eventId, cuerpo, menciones.toList())
                            menciones.clear()
                        } else {
                            val citado = respondiendo
                            respondiendo = null
                            bajarAlPropio = true
                            Conversaciones.enviarTexto(cliente, idSala, cuerpo, menciones.toList(), citado)
                            menciones.clear()
                        }
                        if (original == null) ambito.launch { lista.scrollToItem(0) }
                    }
                },
                enabled = campo.text.isNotBlank() || (compartido != null && editando == null),
                modifier = Modifier.size(48.dp),
            ) { Icon(Iconos.Enviar, contentDescription = "Enviar") }
        }
    }
}

@Composable
private fun SeparadorDia(texto: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Text(
            texto,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 3.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Burbuja(
    cliente: MatrixClient,
    idSala: RoomId,
    evento: TimelineEvent,
    propio: Boolean,
    mostrarAutor: Boolean,
    separado: Boolean,
    hora: String,
    anchoMaximo: Dp,
    onAbrirImagen: (EventId) -> Unit,
    descarga: Float?,
    descargando: Boolean,
    onAbrirArchivo: (RoomMessageEventContent.FileBased) -> Unit,
    onGuardarArchivo: (RoomMessageEventContent.FileBased) -> Unit,
    onResponder: () -> Unit,
    onIrACita: (EventId) -> Unit,
    resaltado: Boolean = false,
    estado: EstadoEnvio? = null,
    editado: Boolean = false,
    onEditar: (() -> Unit)? = null,
    onEliminar: (() -> Unit)? = null,
    eliminando: Boolean = false,
) {
    val colores = MaterialTheme.colorScheme
    val hora = if (editado) "editado · $hora" else hora
    var menuMensaje by remember { mutableStateOf(false) }
    val reacciones by remember(idSala, evento.eventId) {
        cliente.room.getTimelineEventReactionAggregation(idSala, evento.eventId).map { ag ->
            resumirReacciones(ag.reactions.mapValues { (_, evs) -> evs.map { it.sender.full to it.eventId.full } }, cliente.userId.full)
        }
    }.collectAsState(emptyList())
    val tocarReaccion: (String) -> Unit = { clave ->
        when (val a = accionReaccion(clave, reacciones)) {
            is AccionReaccion.Poner -> Conversaciones.reaccionar(cliente, idSala, evento.eventId, a.clave)
            is AccionReaccion.Retirar -> Conversaciones.retirarReaccion(cliente, idSala, EventId(a.evento))
        }
    }
    val contenido = evento.content
    val imagen = contenido?.getOrNull() as? RoomMessageEventContent.FileBased.Image
    val archivo = (contenido?.getOrNull() as? RoomMessageEventContent.FileBased)?.takeIf { it !is RoomMessageEventContent.FileBased.Image }
    val idCitado = idRespuesta(evento)
    val (cuerpo, aviso) = when {
        contenido == null && evento.isEncrypted -> "Descifrando…" to true
        contenido == null -> "" to true
        contenido.isFailure -> "Esperando la clave para descifrar" to true
        else -> when (val c = contenido.getOrNull()) {
            is RoomMessageEventContent.FileBased.Image -> "" to false
            is RoomMessageEventContent -> (if (idCitado != null) quitarCitaHeredada(c.body) else c.body) to false
            else -> "Mensaje no compatible" to true
        }
    }
    val fondo = if (propio) colores.primaryContainer else colores.surfaceContainerHigh
    val tinta = if (propio) colores.onPrimaryContainer else colores.onSurface
    val forma = if (propio) RoundedCornerShape(18.dp, 4.dp, 18.dp, 18.dp) else RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp)
    val abrirEnlace = LocalUriHandler.current
    var enlaceDudoso by remember { mutableStateOf<String?>(null) }
    val coloresTexto = ColoresTexto(
        enlace = if (propio) colores.onPrimaryContainer else colores.primary,
        mencion = if (propio) colores.onPrimaryContainer else colores.primary,
        fondoMencion = (if (propio) colores.onPrimaryContainer else colores.primary).copy(alpha = 0.16f),
        propia = colores.onTertiary,
        fondoPropia = colores.tertiary,
    )
    val contenidoTexto = contenido?.getOrNull() as? RoomMessageEventContent
    val enriquecido = remember(contenidoTexto, cuerpo, aviso, coloresTexto) {
        if (aviso || contenidoTexto == null) AnnotatedString(cuerpo)
        else textoMensaje(contenidoTexto, cuerpo, cliente.userId.full, coloresTexto) { url, enganoso ->
            if (enganoso) enlaceDudoso = url else runCatching { abrirEnlace.openUri(url) }
        }
    }
    enlaceDudoso?.let { url ->
        AvisoEnlace(url, onCerrar = { enlaceDudoso = null }) { runCatching { abrirEnlace.openUri(url) } }
    }

    // Deslizar hacia la derecha para responder.
    val densidad = LocalDensity.current
    val umbral = with(densidad) { UMBRAL_RESPONDER_DP.dp.toPx() }
    val tope = with(densidad) { TOPE_DESLIZAR_DP.dp.toPx() }
    val haptica = LocalHapticFeedback.current
    val responder by rememberUpdatedState(onResponder)
    var arrastre by remember { mutableFloatStateOf(0f) }
    var arrastrando by remember { mutableStateOf(false) }
    val desplazamiento by animateFloatAsState(
        targetValue = if (arrastrando) desplazamientoDeslizar(arrastre, umbral, tope) else 0f,
        animationSpec = if (arrastrando) snap() else spring(),
        label = "deslizar",
    )

    Box(
        Modifier.fillMaxWidth().padding(top = if (separado) 6.dp else 2.dp).alpha(if (eliminando) 0.4f else 1f)
            .pointerInput(evento.eventId) {
                detectHorizontalDragGestures(
                    onDragStart = { arrastrando = true; arrastre = 0f },
                    onDragEnd = {
                        if (arrastre >= umbral) responder()
                        arrastrando = false
                        arrastre = 0f
                    },
                    onDragCancel = { arrastrando = false; arrastre = 0f },
                ) { cambio, dx ->
                    val antes = arrastre
                    arrastre = (arrastre + dx).coerceAtLeast(0f)
                    if (antes < umbral && arrastre >= umbral) haptica.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (arrastre > 0f) cambio.consume()
                }
            },
    ) {
        if (desplazamiento > 0f) {
            Icon(
                Iconos.Responder,
                contentDescription = null,
                tint = colores.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterStart)
                    .graphicsLayer { alpha = (desplazamiento / umbral).coerceIn(0f, 1f) }
                    .size(28.dp)
                    .background(colores.surfaceContainerHigh, RoundedCornerShape(14.dp)).padding(5.dp),
            )
        }
        Column(
            Modifier.fillMaxWidth().graphicsLayer { translationX = desplazamiento },
            horizontalAlignment = if (propio) Alignment.End else Alignment.Start,
        ) {
            if (mostrarAutor && !propio) {
                val autor by remember(idSala, evento.sender) { nombreUsuario(cliente, idSala, evento.sender) }
                    .collectAsState(parteLocal(evento.sender.full))
                Text(
                    autor,
                    style = MaterialTheme.typography.labelMedium,
                    color = colores.tertiary,
                    modifier = Modifier.padding(start = 12.dp, bottom = 2.dp),
                )
            }
            Box {
                when {
                    imagen != null -> BurbujaImagen(cliente, evento, imagen, hora, forma, estado, onMenu = { menuMensaje = true }) { onAbrirImagen(evento.eventId) }
                    archivo != null -> BurbujaArchivo(
                        archivo = archivo,
                        hora = hora,
                        estado = estado,
                        fondo = fondo,
                        tinta = tinta,
                        forma = forma,
                        descarga = descarga,
                        descargando = descargando,
                        onAbrir = { onAbrirArchivo(archivo) },
                        onGuardar = { onGuardarArchivo(archivo) },
                        onMenu = { menuMensaje = true },
                    )
                    else ->
                    Column(
                        Modifier.widthIn(max = anchoMaximo)
                            .then(if (resaltado) Modifier.border(2.dp, colores.tertiary, forma) else Modifier)
                            .clip(forma)
                            .combinedClickable(onClick = {}, onLongClickLabel = "Más acciones", onLongClick = { if (!aviso) menuMensaje = true })
                            .background(fondo).padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        if (idCitado != null) Cita(cliente, idSala, idCitado, tinta) { onIrACita(idCitado) }
                        Row(verticalAlignment = Alignment.Bottom) {
                            if (aviso && evento.isEncrypted) {
                                Icon(Iconos.Candado, contentDescription = null, tint = tinta.copy(alpha = 0.7f), modifier = Modifier.padding(bottom = 4.dp).size(14.dp))
                                Spacer(Modifier.size(6.dp))
                            }
                            TextoConHora(
                                texto = enriquecido,
                                estilo = estiloMensaje(),
                                color = if (aviso) tinta.copy(alpha = 0.7f) else tinta,
                                cursiva = aviso,
                                hora = hora,
                                colorHora = tinta.copy(alpha = 0.7f),
                                estado = estado,
                            )
                        }
                    }
                }
                DropdownMenu(expanded = menuMensaje && !conBloqueo(), onDismissRequest = { menuMensaje = false }) {
                    FilaEmojisMenu(reacciones) { clave -> menuMensaje = false; tocarReaccion(clave) }
                    DropdownMenuItem(
                        text = { Text("Responder") },
                        leadingIcon = { Icon(Iconos.Responder, contentDescription = null) },
                        onClick = { menuMensaje = false; onResponder() },
                    )
                    if (onEditar != null && !aviso && imagen == null && archivo == null) {
                        DropdownMenuItem(
                            text = { Text("Editar") },
                            leadingIcon = { Icon(Iconos.Editar, contentDescription = null) },
                            onClick = { menuMensaje = false; onEditar() },
                        )
                    }
                    if (onEliminar != null) {
                        DropdownMenuItem(
                            text = { Text("Eliminar") },
                            leadingIcon = { Icon(Iconos.Eliminar, contentDescription = null) },
                            colors = MenuDefaults.itemColors(textColor = colores.error, leadingIconColor = colores.error),
                            onClick = { menuMensaje = false; onEliminar() },
                        )
                    }
                }
            }
            if (reacciones.isNotEmpty()) FilaReacciones(reacciones, propio, anchoMaximo, tocarReaccion)
        }
    }
}

@Composable
private fun ConfirmarEliminar(onCerrar: () -> Unit, onEliminar: () -> Unit) {
    if (conBloqueo()) return
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("¿Eliminar el mensaje?") },
        text = { Text("Se elimina para todos los de la conversación y no se puede deshacer.") },
        confirmButton = {
            TextButton(onClick = { onCerrar(); onEliminar() }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } },
    )
}

/** El texto del enlace muestra un sitio y la dirección es otra. */
@Composable
private fun AvisoEnlace(url: String, onCerrar: () -> Unit, onAbrir: () -> Unit) {
    if (conBloqueo()) return
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Este enlace lleva a otro sitio") },
        text = { Text(url.take(300)) },
        confirmButton = { TextButton(onClick = { onCerrar(); onAbrir() }) { Text("Abrir") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } },
    )
}

/** Texto con la hora al final de la última línea si cabe; si no, debajo a la derecha (como en WhatsApp). */
@Composable
private fun TextoConHora(texto: AnnotatedString, estilo: TextStyle, color: Color, cursiva: Boolean, hora: String, colorHora: Color, estado: EstadoEnvio? = null) {
    val disposicion = remember { arrayOfNulls<TextLayoutResult>(1) }
    Layout(
        content = {
            Text(
                texto,
                style = estilo,
                color = color,
                fontStyle = if (cursiva) FontStyle.Italic else FontStyle.Normal,
                onTextLayout = { disposicion[0] = it },
            )
            Pie(hora, estado, colorHora)
        },
    ) { medibles, restricciones ->
        val cuerpo = medibles[0].measure(restricciones.copy(minWidth = 0))
        val marca = medibles[1].measure(Constraints())
        val hueco = 8.dp.roundToPx()
        val d = disposicion[0]
        val ultimaLinea = if (d == null || d.lineCount == 0) cuerpo.width
        else (d.getLineRight(d.lineCount - 1) - d.getLineLeft(d.lineCount - 1)).roundToInt()
        val maximoAncho = if (restricciones.hasBoundedWidth) restricciones.maxWidth else Int.MAX_VALUE
        val cabe = ultimaLinea + hueco + marca.width <= maximoAncho
        val ancho = (if (cabe) maxOf(cuerpo.width, ultimaLinea + hueco + marca.width) else maxOf(cuerpo.width, marca.width))
            .coerceIn(restricciones.minWidth, maximoAncho)
        val alto = if (cabe) maxOf(cuerpo.height, marca.height) else cuerpo.height + marca.height
        layout(ancho, alto) {
            cuerpo.place(0, 0)
            marca.place(ancho - marca.width, alto - marca.height)
        }
    }
}

/** Mensaje citado dentro de una respuesta. Al tocarlo se va a él si está cargado. */
@Composable
private fun Cita(cliente: MatrixClient, idSala: RoomId, idCitado: EventId, tinta: Color, onTocar: () -> Unit) {
    val citado by remember(idSala, idCitado) {
        cliente.room.getTimelineEvent(idSala, idCitado) {
            fetchTimeout = 5.seconds
            decryptionTimeout = 10.seconds
        }
    }.collectAsState(null)
    val e = citado
    val autor = when {
        e == null -> ""
        e.sender == cliente.userId -> "Tú"
        else -> remember(idSala, e.sender) { nombreUsuario(cliente, idSala, e.sender) }
            .collectAsState(parteLocal(e.sender.full)).value
    }
    val texto = if (e == null) "Mensaje no disponible" else extractoCita(textoResumen(e))
    val fondoCita = if (isSystemInDarkTheme()) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.6f)
    Column(
        Modifier.padding(top = 2.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(fondoCita)
            .clickable(onClickLabel = "Ir al mensaje citado", onClick = onTocar)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        if (autor.isNotEmpty()) {
            Text(autor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.tertiary, maxLines = 1)
        }
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 18.sp),
            color = tinta.copy(alpha = 0.8f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Barra sobre el campo de texto con el mensaje al que se va a responder. */
@Composable
private fun BarraRespuesta(cliente: MatrixClient, idSala: RoomId, citado: TimelineEvent, onCancelar: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    val autor = if (citado.sender == cliente.userId) "ti" else remember(idSala, citado.sender) {
        nombreUsuario(cliente, idSala, citado.sender)
    }.collectAsState(parteLocal(citado.sender.full)).value
    Row(
        Modifier.fillMaxWidth().padding(start = 56.dp, end = 12.dp, top = 4.dp)
            .background(colores.surfaceContainer, RoundedCornerShape(16.dp))
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Iconos.Responder, contentDescription = null, tint = colores.tertiary, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text("Respondiendo a $autor", style = MaterialTheme.typography.labelMedium, color = colores.tertiary, maxLines = 1)
            Text(
                extractoCita(textoResumen(citado)),
                style = MaterialTheme.typography.bodyMedium,
                color = colores.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCancelar) { Icon(Iconos.Cerrar, contentDescription = "Cancelar respuesta", modifier = Modifier.size(20.dp)) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BurbujaImagen(
    cliente: MatrixClient,
    evento: TimelineEvent,
    imagen: RoomMessageEventContent.FileBased.Image,
    hora: String,
    forma: RoundedCornerShape,
    envio: EstadoEnvio?,
    onMenu: () -> Unit,
    onAbrir: () -> Unit,
) {
    val clave = evento.eventId.full
    var estado by remember(clave) { mutableStateOf<ImageBitmap?>(null) }
    var fallo by remember(clave) { mutableStateOf(false) }
    LaunchedEffect(clave) {
        val b = Imagenes.miniatura(cliente, clave, imagen)
        if (b == null) fallo = true else estado = b
    }
    Box(
        Modifier.widthIn(max = 260.dp).fillMaxWidth(0.75f)
            .aspectRatio(proporcion(imagen.info?.width, imagen.info?.height))
            .clip(forma)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .combinedClickable(onClickLabel = "Ver imagen", onLongClickLabel = "Más acciones", onLongClick = onMenu) { if (estado != null) onAbrir() },
        contentAlignment = Alignment.Center,
    ) {
        val b = estado
        when {
            b != null -> Image(b, contentDescription = "Imagen", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            fallo -> Text(
                "No se ha podido cargar la imagen",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
            )
            else -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        Pie(
            hora,
            envio,
            Color.White,
            Modifier.align(Alignment.BottomEnd).padding(6.dp)
                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun OpcionAdjuntar(icono: ImageVector, titulo: String, detalle: String, onClick: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = {
            Column {
                Text(titulo, style = MaterialTheme.typography.bodyLarge)
                Text(detalle, style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant)
            }
        },
        leadingIcon = {
            Box(
                Modifier.size(40.dp).background(colores.primaryContainer, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(icono, contentDescription = null, tint = colores.onPrimaryContainer, modifier = Modifier.size(22.dp)) }
        },
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}

/** Archivo (PDF, documento, vídeo, audio…): se toca para abrirlo; el botón lo guarda donde elija el usuario. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BurbujaArchivo(
    archivo: RoomMessageEventContent.FileBased,
    hora: String,
    estado: EstadoEnvio?,
    fondo: Color,
    tinta: Color,
    forma: RoundedCornerShape,
    descarga: Float?,
    descargando: Boolean,
    onAbrir: () -> Unit,
    onGuardar: () -> Unit,
    onMenu: () -> Unit,
) {
    val nombre = Archivos.nombreDe(archivo)
    val etiqueta = etiquetaExtension(nombre)
    val tamano = archivo.info?.size?.let { tamanoLegible(it) }
    val detalle = when {
        descargando && descarga != null -> "Descargando… ${(descarga * 100).toInt()} %"
        descargando -> "Descargando…"
        else -> listOfNotNull(tamano, etiqueta.ifEmpty { null }).joinToString(" · ")
    }
    Column(
        Modifier.fillMaxWidth(0.8f).clip(forma).background(fondo)
            .combinedClickable(onClickLabel = "Abrir archivo", onLongClickLabel = "Más acciones", onLongClick = onMenu) { if (!descargando) onAbrir() }
            .padding(start = 10.dp, top = 8.dp, end = 4.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                Modifier.size(width = 40.dp, height = 48.dp).background(Color.Black.copy(alpha = 0.22f), RoundedCornerShape(8.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Iconos.Documento, contentDescription = null, tint = tinta, modifier = Modifier.size(22.dp))
                if (etiqueta.isNotEmpty()) {
                    Text(etiqueta, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), fontWeight = FontWeight.Bold, color = tinta)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    nombre,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                    fontWeight = FontWeight.Medium,
                    color = tinta,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detalle.isNotEmpty()) {
                    Text(detalle, style = MaterialTheme.typography.labelMedium, color = tinta.copy(alpha = 0.75f))
                }
            }
            IconButton(onClick = onGuardar, enabled = !descargando) {
                Icon(Iconos.Guardar, contentDescription = "Guardar en el móvil", tint = tinta.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
            }
        }
        if (descargando) {
            val p = descarga
            if (p != null) {
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(end = 8.dp, top = 2.dp))
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(end = 8.dp, top = 2.dp))
            }
        }
        Pie(hora, estado, tinta.copy(alpha = 0.7f), Modifier.align(Alignment.End).padding(end = 8.dp, top = 2.dp))
    }
}

/** Archivo propio que se está subiendo, con su progreso. */
@Composable
private fun EnvioEnCurso(pendiente: RoomOutboxMessage<*>) {
    val c = pendiente.content as? RoomMessageEventContent.FileBased ?: return
    val progreso by pendiente.mediaUploadProgress.collectAsState()
    val p = progreso
    val nombre = Archivos.nombreDe(c)
    val texto = when {
        pendiente.sendError != null -> "No se ha podido enviar $nombre"
        p != null && p.total != null -> "Enviando $nombre… ${tamanoLegible(p.transferred)} de ${tamanoLegible(p.total!!)}"
        else -> "Enviando $nombre…"
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text(
            texto,
            style = MaterialTheme.typography.labelMedium,
            color = if (pendiente.sendError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (pendiente.sendError == null) {
            val total = p?.total
            if (p != null && total != null && total > 0) {
                LinearProgressIndicator(progress = { (p.transferred.toFloat() / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
            }
        }
    }
}

/** Hora (con «editado» si lo está) y, en los mensajes propios, una marca si ha llegado al servidor o dos si lo han leído. */
@Composable
private fun Pie(hora: String, estado: EstadoEnvio?, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(hora, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
        when (estado) {
            EstadoEnvio.ENVIADO -> Icon(Iconos.Check, contentDescription = "Enviado", tint = color, modifier = Modifier.size(14.dp))
            EstadoEnvio.LEIDO -> Icon(Iconos.DobleCheck, contentDescription = "Leído", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
            null -> Unit
        }
    }
}

/** Barra sobre el campo de texto mientras se edita un mensaje propio. */
@Composable
private fun BarraEdicion(original: TimelineEvent, onCancelar: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = 56.dp, end = 12.dp, top = 4.dp)
            .background(colores.surfaceContainer, RoundedCornerShape(16.dp))
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Iconos.Editar, contentDescription = null, tint = colores.tertiary, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text("Editando mensaje", style = MaterialTheme.typography.labelMedium, color = colores.tertiary, maxLines = 1)
            Text(
                extractoCita(textoResumen(original)),
                style = MaterialTheme.typography.bodyMedium,
                color = colores.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCancelar) { Icon(Iconos.Cerrar, contentDescription = "Cancelar edición", modifier = Modifier.size(20.dp)) }
    }
}
