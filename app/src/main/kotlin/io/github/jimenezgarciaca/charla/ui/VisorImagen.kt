package io.github.jimenezgarciaca.charla.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.core.model.EventId
import de.connect2x.trixnity.core.model.RoomId
import de.connect2x.trixnity.core.model.events.m.room.RoomMessageEventContent
import io.github.jimenezgarciaca.charla.datos.Imagenes

/** Imagen a pantalla completa: pellizcar para ampliar, doble toque para volver al tamaño original. */
@Composable
fun PantallaImagen(cliente: MatrixClient, idSala: RoomId, idEvento: EventId, onVolver: () -> Unit) {
    val evento by remember(idSala, idEvento) { cliente.room.getTimelineEvent(idSala, idEvento) }.collectAsState(null)
    val imagen = evento?.content?.getOrNull() as? RoomMessageEventContent.FileBased.Image
    var bitmap by remember(idEvento) { mutableStateOf<ImageBitmap?>(null) }
    var fallo by remember(idEvento) { mutableStateOf(false) }
    var escala by remember { mutableFloatStateOf(1f) }
    var desplazamiento by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(imagen) {
        if (imagen != null) {
            val b = Imagenes.completa(cliente, idEvento.full, imagen)
            if (b == null) fallo = true else bitmap = b
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    escala = (escala * zoom).coerceIn(1f, 6f)
                    desplazamiento = if (escala == 1f) Offset.Zero else desplazamiento + pan
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { escala = 1f; desplazamiento = Offset.Zero })
            },
        contentAlignment = Alignment.Center,
    ) {
        val b = bitmap
        when {
            b != null -> Image(
                b,
                contentDescription = "Imagen",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = escala
                    scaleY = escala
                    translationX = desplazamiento.x
                    translationY = desplazamiento.y
                },
            )
            fallo -> Text("No se ha podido cargar la imagen", color = Color.White)
            else -> CircularProgressIndicator(color = Color.White)
        }
        IconButton(
            onClick = onVolver,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(4.dp)
                .background(Color.Black.copy(alpha = 0.4f), androidx.compose.foundation.shape.CircleShape),
        ) { Icon(Iconos.Volver, contentDescription = "Volver", tint = Color.White) }
    }
}
