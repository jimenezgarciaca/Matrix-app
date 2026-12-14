package io.github.jimenezgarciaca.charla.ui

import androidx.compose.foundation.background
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import de.connect2x.trixnity.core.model.EventId
import io.github.jimenezgarciaca.charla.datos.Avisos
import io.github.jimenezgarciaca.charla.datos.Imagenes
import io.github.jimenezgarciaca.charla.logica.proporcion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.flatten
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.room.message.text
import de.connect2x.trixnity.client.room.toFlowList
import de.connect2x.trixnity.client.store.TimelineEvent
import de.connect2x.trixnity.client.store.eventId
import de.connect2x.trixnity.client.store.isEncrypted
import de.connect2x.trixnity.client.store.originTimestamp
import de.connect2x.trixnity.client.store.sender
import de.connect2x.trixnity.core.model.RoomId
import de.connect2x.trixnity.core.model.events.ClientEvent
import de.connect2x.trixnity.core.model.events.m.room.RoomMessageEventContent
import io.github.jimenezgarciaca.charla.logica.horaMensaje
import io.github.jimenezgarciaca.charla.logica.parteLocal
import io.github.jimenezgarciaca.charla.logica.separadorDia
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val PAGINA = 40

@Composable
fun PantallaConversacion(cliente: MatrixClient, idSala: RoomId, onVolver: () -> Unit, onAbrirImagen: (EventId) -> Unit) {
    val sala by remember(idSala) { cliente.room.getById(idSala) }.collectAsState(null)
    val maximo = remember(idSala) { MutableStateFlow(PAGINA) }
    val eventos by remember(idSala) {
        cliente.room.getLastTimelineEvents(idSala) { fetchSize = PAGINA.toLong() }
            .toFlowList(maximo)
            .flatten()
    }.collectAsState(emptyList())

    // Solo mensajes: los cambios de estado (miembros, nombre, cifrado…) no se muestran.
    val mensajes = eventos.filter { it.event is ClientEvent.RoomEvent.MessageEvent<*> }
    val lista = rememberLazyListState()
    val ambito = rememberCoroutineScope()
    var texto by rememberSaveable(idSala) { mutableStateOf("") }
    val context = LocalContext.current
    val enviandoImagenes by Imagenes.enviando.collectAsState()
    var errorImagen by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(idSala) { Avisos.quitar(context, idSala) }
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) Imagenes.enviar(context, cliente, idSala, uri) { errorImagen = it }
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
        if (ultimoId != null) cliente.api.room.setReadMarkers(idSala, fullyRead = ultimoId, read = ultimoId)
    }

    val nombre = sala?.let { nombreSala(cliente, it) } ?: ""
    val zona = ZoneId.systemDefault()
    val hoy = LocalDate.now(zona)

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
        }

        LazyColumn(
            state = lista,
            reverseLayout = true,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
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
                        hora = horaMensaje(Instant.ofEpochMilli(e.originTimestamp), zona),
                        onAbrirImagen = onAbrirImagen,
                    )
                }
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
        errorImagen?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = {
                    errorImagen = null
                    selector.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.size(48.dp),
            ) { Icon(Iconos.Imagen, contentDescription = "Enviar imagen") }
            TextField(
                value = texto,
                onValueChange = { texto = it },
                placeholder = { Text("Mensaje") },
                maxLines = 5,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Default),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f),
            )
            FilledIconButton(
                onClick = {
                    val cuerpo = texto.trim()
                    if (cuerpo.isNotEmpty()) {
                        texto = ""
                        ambito.launch {
                            cliente.room.sendMessage(idSala) { text(cuerpo) }
                            lista.scrollToItem(0)
                        }
                    }
                },
                enabled = texto.isNotBlank(),
                modifier = Modifier.size(48.dp),
            ) { Icon(Iconos.Enviar, contentDescription = "Enviar") }
        }
    }
}

@Composable
private fun SeparadorDia(texto: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(
            texto,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun Burbuja(
    cliente: MatrixClient,
    idSala: RoomId,
    evento: TimelineEvent,
    propio: Boolean,
    mostrarAutor: Boolean,
    hora: String,
    onAbrirImagen: (EventId) -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    val contenido = evento.content
    val imagen = contenido?.getOrNull() as? RoomMessageEventContent.FileBased.Image
    val (cuerpo, aviso) = when {
        contenido == null && evento.isEncrypted -> "Descifrando…" to true
        contenido == null -> "" to true
        contenido.isFailure -> "Esperando la clave para descifrar" to true
        else -> when (val c = contenido.getOrNull()) {
            is RoomMessageEventContent.FileBased.Image -> "" to false
            is RoomMessageEventContent -> c.body to false
            else -> "Mensaje no compatible" to true
        }
    }
    val fondo = if (propio) colores.primary else colores.surfaceContainerHigh
    val tinta = if (propio) colores.onPrimary else colores.onSurface
    val forma = if (propio) RoundedCornerShape(20.dp, 4.dp, 20.dp, 20.dp) else RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp)

    Column(
        Modifier.fillMaxWidth().padding(top = if (mostrarAutor) 8.dp else 2.dp),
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
        if (imagen != null) {
            BurbujaImagen(cliente, evento, imagen, hora, forma) { onAbrirImagen(evento.eventId) }
            return@Column
        }
        Row(
            Modifier.widthIn(max = 300.dp).background(fondo, forma).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (aviso && evento.isEncrypted) {
                Icon(Iconos.Candado, contentDescription = null, tint = tinta.copy(alpha = 0.7f), modifier = Modifier.size(14.dp).padding(end = 2.dp))
                Spacer(Modifier.size(6.dp))
            }
            Text(
                cuerpo,
                style = MaterialTheme.typography.bodyLarge,
                color = if (aviso) tinta.copy(alpha = 0.7f) else tinta,
                fontStyle = if (aviso) FontStyle.Italic else FontStyle.Normal,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.size(8.dp))
            Text(hora, style = MaterialTheme.typography.labelSmall, color = tinta.copy(alpha = 0.7f))
        }
    }
}


@Composable
private fun BurbujaImagen(
    cliente: MatrixClient,
    evento: TimelineEvent,
    imagen: RoomMessageEventContent.FileBased.Image,
    hora: String,
    forma: RoundedCornerShape,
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
            .clickable(enabled = estado != null, onClickLabel = "Ver imagen", onClick = onAbrir),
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
        Text(
            hora,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
