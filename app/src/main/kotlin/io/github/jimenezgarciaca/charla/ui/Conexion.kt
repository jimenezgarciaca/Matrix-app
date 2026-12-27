package io.github.jimenezgarciaca.charla.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.clientserverapi.client.SyncState
import io.github.jimenezgarciaca.charla.datos.Red
import io.github.jimenezgarciaca.charla.logica.estadoConexion
import io.github.jimenezgarciaca.charla.logica.textoConexion
import kotlinx.coroutines.delay

/**
 * Aviso bajo la cabecera cuando el móvil no tiene red o el servidor no responde. El fallo del servidor se muestra
 * si la sincronización lleva 3 segundos en error, para no parpadear en un corte breve.
 */
@Composable
fun AvisoConexion(cliente: MatrixClient, pendientes: Int = 0) {
    val hayRed by Red.hayRed.collectAsState()
    val estadoSync by cliente.syncState.collectAsState()
    val fallo = estadoSync == SyncState.ERROR || estadoSync == SyncState.TIMEOUT
    var falloSostenido by remember { mutableStateOf(false) }
    LaunchedEffect(fallo) {
        falloSostenido = false
        if (fallo) {
            delay(3_000)
            falloSostenido = true
        }
    }
    val texto = textoConexion(estadoConexion(hayRed, falloSostenido), pendientes) ?: return
    Text(
        texto,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 20.dp, vertical = 6.dp),
    )
}
