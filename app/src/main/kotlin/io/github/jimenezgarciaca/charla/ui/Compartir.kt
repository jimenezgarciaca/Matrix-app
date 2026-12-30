package io.github.jimenezgarciaca.charla.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.flattenValues
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.core.model.RoomId
import de.connect2x.trixnity.core.model.events.m.room.Membership
import io.github.jimenezgarciaca.charla.datos.Compartido
import io.github.jimenezgarciaca.charla.logica.MAX_COMPARTIDOS

/** Elegir la conversación para lo que ha compartido otra app. Elegirla no envía nada: se revisa y se envía allí. */
@Composable
fun PantallaCompartir(cliente: MatrixClient, compartido: Compartido, onElegir: (RoomId) -> Unit, onCancelar: () -> Unit) {
    val salas by remember(cliente) { cliente.room.getAll().flattenValues() }.collectAsState(emptySet())
    var consulta by rememberSaveable { mutableStateOf("") }
    val visibles = salas.filter { it.membership == Membership.JOIN }.sortedByDescending { it.lastRelevantEventTimestamp }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCancelar) { Icon(Iconos.Cerrar, contentDescription = "Cancelar") }
            Text("¿A quién se lo envías?", style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (compartido.adjuntos.isNotEmpty()) LineaAdjuntos(compartido)
            if (compartido.texto.isNotEmpty()) {
                Text(compartido.texto, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (compartido.sobran) {
                Text(
                    "Solo se envían los primeros $MAX_COMPARTIDOS",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        TextField(
            value = consulta,
            onValueChange = { consulta = it },
            placeholder = { Text("Buscar conversación") },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        )
        LazyColumn(Modifier.fillMaxSize()) {
            items(visibles, key = { it.roomId.full }) { sala -> FilaSala(cliente, sala, consulta, onElegir) }
        }
    }
}

@Composable
private fun LineaAdjuntos(c: Compartido, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(
            if (c.adjuntos.all { it.foto }) Iconos.Imagen else Iconos.Documento,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Text(c.resumen, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Barra sobre el campo de texto con las fotos o archivos que saldrán al pulsar enviar. */
@Composable
fun BarraCompartido(c: Compartido, onQuitar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(16.dp))
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineaAdjuntos(c, Modifier.weight(1f))
        IconButton(onClick = onQuitar) { Icon(Iconos.Cerrar, contentDescription = "No enviar los adjuntos") }
    }
}
