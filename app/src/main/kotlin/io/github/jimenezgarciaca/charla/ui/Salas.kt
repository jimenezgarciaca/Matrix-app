package io.github.jimenezgarciaca.charla.ui

import de.connect2x.trixnity.clientserverapi.client.SyncState
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import de.connect2x.trixnity.core.model.EventId
import io.github.jimenezgarciaca.charla.datos.Indice
import io.github.jimenezgarciaca.charla.datos.Resultado
import io.github.jimenezgarciaca.charla.datos.Sesion
import io.github.jimenezgarciaca.charla.logica.Diagnostico
import android.os.SystemClock
import io.github.jimenezgarciaca.charla.logica.palabrasConsulta
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.flattenValues
import de.connect2x.trixnity.client.notification
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.store.relatesTo
import de.connect2x.trixnity.client.store.Room
import de.connect2x.trixnity.client.store.TimelineEvent
import de.connect2x.trixnity.client.store.isEncrypted
import de.connect2x.trixnity.client.store.sender
import de.connect2x.trixnity.client.user
import de.connect2x.trixnity.client.verification
import de.connect2x.trixnity.client.verification.VerificationService.SelfVerificationMethods
import de.connect2x.trixnity.core.model.RoomId
import de.connect2x.trixnity.core.model.UserId
import de.connect2x.trixnity.core.model.events.m.room.Membership
import de.connect2x.trixnity.core.model.events.RedactedRoomEventContent
import de.connect2x.trixnity.core.model.events.m.room.RoomMessageEventContent
import io.github.jimenezgarciaca.charla.logica.eraMensaje
import io.github.jimenezgarciaca.charla.logica.quitarCitaHeredada
import io.github.jimenezgarciaca.charla.logica.coincide
import io.github.jimenezgarciaca.charla.logica.etiquetaFecha
import io.github.jimenezgarciaca.charla.logica.parteLocal
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Composable
fun PantallaSalas(
    cliente: MatrixClient,
    sesion: Sesion,
    onAbrir: (RoomId) -> Unit,
    onAbrirMensaje: (RoomId, EventId) -> Unit,
    onVerificar: () -> Unit,
    onCerrarSesion: () -> Unit,
) {
    val salas by remember(cliente) { cliente.room.getAll().flattenValues() }.collectAsState(emptySet())
    val metodos by remember(cliente) { cliente.verification.getSelfVerificationMethods() }.collectAsState(null)
    var buscando by rememberSaveable { mutableStateOf(false) }
    var consulta by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var ajustando by remember { mutableStateOf(false) }
    val inicio = remember { SystemClock.elapsedRealtime() }
    var confirmarSalida by remember { mutableStateOf(false) }

    val visibles = salas
        .filter { it.membership == Membership.JOIN }
        .sortedByDescending { it.lastRelevantEventTimestamp }
    LaunchedEffect(visibles.isNotEmpty()) {
        if (visibles.isNotEmpty()) Diagnostico.anotar("Lista de salas en ${SystemClock.elapsedRealtime() - inicio} ms (${visibles.size})")
    }

    // Búsqueda general de mensajes en el índice local, además del filtro de salas por nombre.
    val context = LocalContext.current
    val version by Indice.version.collectAsState()
    var resultados by remember { mutableStateOf<List<Resultado>>(emptyList()) }
    LaunchedEffect(buscando, consulta, version) {
        if (!buscando) {
            resultados = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        resultados = Indice.buscar(context, consulta, null)
    }
    val palabras = palabrasConsulta(consulta)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (buscando) {
                TextField(
                    value = consulta,
                    onValueChange = { consulta = it },
                    placeholder = { Text("Buscar salas y mensajes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { buscando = false; consulta = "" }) {
                    Icon(Iconos.Cerrar, contentDescription = "Cerrar búsqueda")
                }
            } else {
                Text("Charla", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { buscando = true }) { Icon(Iconos.Buscar, contentDescription = "Buscar") }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Iconos.Mas, contentDescription = "Más opciones") }
                DropdownMenu(expanded = menu && !conBloqueo(), onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(cliente.userId.full) },
                        onClick = {},
                        enabled = false,
                    )
                    DropdownMenuItem(text = { Text("Actualización") }, onClick = { menu = false; ajustando = true })
                    DropdownMenuItem(text = { Text("Compartir informe") }, onClick = { menu = false; compartirInforme(context, sesion) })
                    DropdownMenuItem(text = { Text("Verificar esta sesión") }, onClick = { menu = false; onVerificar() })
                    DropdownMenuItem(text = { Text("Cerrar sesión") }, onClick = { menu = false; confirmarSalida = true })
                }
            }
        }

        // Barra fina mientras se sincroniza por primera vez o se reconecta (siempre ocupa su sitio, para no mover la lista).
        val estadoSync by cliente.syncState.collectAsState()
        val conectando = estadoSync == SyncState.INITIAL_SYNC || estadoSync == SyncState.TIMEOUT || estadoSync == SyncState.ERROR
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (conectando) LinearProgressIndicator(Modifier.fillMaxSize())
        }
        AvisoConexion(cliente)

        if (metodos is SelfVerificationMethods.CrossSigningEnabled) AvisoVerificacion(onVerificar)

        if (visibles.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (salas.isEmpty()) "Sincronizando…" else "No hay salas",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(visibles, key = { it.roomId.full }) { sala ->
                    FilaSala(cliente, sala, consulta, onAbrir)
                }
                if (resultados.isNotEmpty()) {
                    item {
                        Text(
                            "Mensajes",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                        )
                    }
                    items(resultados, key = { "m:" + it.sala.full + it.evento.full }) { r ->
                        val sala = visibles.firstOrNull { it.roomId == r.sala }
                        val nombre = sala?.let { nombreSala(cliente, it) } ?: ""
                        FilaResultado(cliente, r, palabras, sala = nombre) { onAbrirMensaje(r.sala, r.evento) }
                    }
                }
            }
        }
    }

    if (ajustando && !conBloqueo()) DialogoActualizacion(sesion) { ajustando = false }
    if (confirmarSalida && !conBloqueo()) {
        AlertDialog(
            onDismissRequest = { confirmarSalida = false },
            title = { Text("Cerrar sesión") },
            text = {
                Text("Se borran del móvil la sesión, las claves de cifrado y los mensajes. Para leer el historial cifrado al volver necesitarás la clave de recuperación u otra sesión verificada.")
            },
            confirmButton = { TextButton(onClick = { confirmarSalida = false; onCerrarSesion() }) { Text("Cerrar sesión") } },
            dismissButton = { TextButton(onClick = { confirmarSalida = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun AvisoVerificacion(onVerificar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(16.dp))
            .clickable(onClick = onVerificar)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Iconos.Candado, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Esta sesión no está verificada. Los mensajes cifrados antiguos no se pueden leer.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                "Verificar ahora",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
internal fun FilaSala(cliente: MatrixClient, sala: Room, consulta: String, onAbrir: (RoomId) -> Unit) {
    val nombre = nombreSala(cliente, sala)
    if (!coincide(nombre, consulta)) return

    val noLeidos by remember(sala.roomId) { cliente.notification.getCount(sala.roomId) }.collectAsState(0)
    val sinLeer by remember(sala.roomId) { cliente.notification.isUnread(sala.roomId) }.collectAsState(false)
    val ultimo = ultimoMensaje(cliente, sala)
    val destacado = noLeidos > 0 || sinLeer
    val colores = MaterialTheme.colorScheme

    Row(
        Modifier.fillMaxWidth().clickable { onAbrir(sala.roomId) }.padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(nombre)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    nombre,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (destacado) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                sala.lastRelevantEventTimestamp?.let {
                    Text(
                        etiquetaFecha(Instant.ofEpochMilli(it.toEpochMilliseconds()), Instant.now(), ZoneId.systemDefault()),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (destacado) colores.primary else colores.onSurfaceVariant,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    ultimo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (destacado) colores.onSurface else colores.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (noLeidos > 0) {
                    Spacer(Modifier.size(8.dp))
                    Box(
                        Modifier.widthIn(min = 20.dp).background(colores.primary, CircleShape).padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (noLeidos > 99) "99+" else "$noLeidos", style = MaterialTheme.typography.labelSmall, color = colores.onPrimary)
                    }
                }
            }
        }
    }
}

/** Nombre de la sala: el explícito o, si no tiene, los nombres de los participantes destacados. */
@Composable
fun nombreSala(cliente: MatrixClient, sala: Room): String {
    val nombre = sala.name
    nombre?.explicitName?.let { return it }
    val heroes = nombre?.heroes.orEmpty().take(3)
    val flujo: Flow<List<String>> = remember(sala.roomId, heroes) {
        if (heroes.isEmpty()) flowOf(emptyList())
        else combine(heroes.map { h -> nombreUsuario(cliente, sala.roomId, h) }) { it.toList() }
    }
    val nombres by flujo.collectAsState(heroes.map { parteLocal(it.full) })
    if (nombres.isEmpty()) return if (nombre?.isEmpty == true) "Sala vacía" else sala.roomId.full
    val otros = nombre?.otherUsersCount ?: 0
    return if (otros > 0) nombres.joinToString(", ") + " y $otros más" else nombres.joinToString(", ")
}

fun nombreUsuario(cliente: MatrixClient, sala: RoomId, usuario: UserId): Flow<String> =
    cliente.user.getById(sala, usuario).map { it?.name ?: parteLocal(usuario.full) }

@Composable
private fun ultimoMensaje(cliente: MatrixClient, sala: Room): String {
    val id = sala.lastRelevantEventId ?: return ""
    val evento by remember(sala.roomId, id) { cliente.room.getTimelineEvent(sala.roomId, id) }.collectAsState(null)
    val e = evento ?: return ""
    val texto = textoResumen(e)
    if (sala.isDirect) return texto
    if (e.sender == cliente.userId) return "Tú: $texto"
    val autor by remember(sala.roomId, e.sender) { nombreUsuario(cliente, sala.roomId, e.sender) }
        .collectAsState(parteLocal(e.sender.full))
    return "$autor: $texto"
}

fun textoResumen(e: TimelineEvent): String {
    val contenido = e.content
    return when {
        contenido == null && e.isEncrypted -> "Mensaje cifrado"
        contenido == null -> ""
        contenido.isFailure -> "No se puede descifrar"
        else -> when (val c = contenido.getOrNull()) {
            is RoomMessageEventContent.FileBased.Image -> "Imagen"
            is RoomMessageEventContent.FileBased -> "Archivo: ${c.fileName ?: c.body}"
            is RoomMessageEventContent -> if (c.relatesTo?.replyTo != null || e.relatesTo?.replyTo != null) quitarCitaHeredada(c.body) else c.body
            is RedactedRoomEventContent -> if (eraMensaje(c.eventType)) "Mensaje eliminado" else ""
            else -> ""
        }
    }
}
