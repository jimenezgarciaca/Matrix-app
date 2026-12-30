package io.github.jimenezgarciaca.charla.ui

import androidx.compose.runtime.remember
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.verification
import de.connect2x.trixnity.core.model.EventId
import de.connect2x.trixnity.core.model.RoomId
import io.github.jimenezgarciaca.charla.datos.EstadoSesion
import io.github.jimenezgarciaca.charla.datos.Sesion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun App(sesion: Sesion) {
    val estado by sesion.estado.collectAsState()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        when (val e = estado) {
            EstadoSesion.Cargando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            EstadoSesion.SinSesion -> PantallaInicioSesion(sesion)
            is EstadoSesion.Fallo -> PantallaFallo(e.mensaje, sesion)
            is EstadoSesion.Activa -> Principal(e.cliente, sesion)
        }
    }
}

private const val SALAS = "salas"
private const val VERIFICAR = "verificar"
private const val SALA = "sala:"
private const val IMAGEN = "imagen:"

@Composable
private fun Principal(cliente: MatrixClient, sesion: Sesion) {
    var pantalla by rememberSaveable { mutableStateOf(SALAS) }
    // Mensaje al que ir al abrir una sala desde la búsqueda general.
    var salto by remember { mutableStateOf<EventId?>(null) }
    LaunchedEffect(pantalla) { if (!pantalla.startsWith(SALA)) salto = null }
    val ambito = rememberCoroutineScope()

    // Permiso de notificaciones (Android 13+). Si se deniega, la app funciona sin avisos.
    val context = LocalContext.current
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Sala que abrir al tocar una notificación.
    val pendiente by sesion.salaPendiente.collectAsState()
    // Solo se abre si es una sala de la cuenta: la actividad es exportada y otra app podría pedir cualquiera.
    LaunchedEffect(pendiente) {
        val id = pendiente ?: return@LaunchedEffect
        sesion.salaPendiente.value = null
        if (cliente.room.getById(RoomId(id)).first() != null) pantalla = SALA + id
    }

    // Lo compartido desde otra app: primero se elige la conversación; al salir de ella sin enviarlo, se descarta.
    val compartido by sesion.compartido.collectAsState()
    LaunchedEffect(pantalla) {
        val sala = sesion.compartido.value?.sala ?: return@LaunchedEffect
        if (pantalla != SALA + sala && !pantalla.startsWith(IMAGEN + sala)) sesion.compartido.value = null
    }

    // Si otra sesión pide verificar esta, se abre la pantalla de verificación.
    val activa by cliente.verification.activeDeviceVerification.collectAsState()
    LaunchedEffect(activa) { if (activa != null) pantalla = VERIFICAR }

    // Desde el visor se vuelve a la sala; desde una sala, a la lista.
    val volver: () -> Unit = {
        pantalla = if (pantalla.startsWith(IMAGEN)) SALA + pantalla.removePrefix(IMAGEN).substringBefore('|') else SALAS
    }
    BackHandler(enabled = pantalla != SALAS, onBack = volver)

    val porRepartir = compartido?.takeIf { it.sala == null }
    if (porRepartir != null) {
        BackHandler { sesion.compartido.value = null }
        PantallaCompartir(
            cliente = cliente,
            compartido = porRepartir,
            onElegir = { sala ->
                pantalla = SALA + sala.full
                sesion.compartido.value = porRepartir.copy(sala = sala.full)
            },
            onCancelar = { sesion.compartido.value = null },
        )
        return
    }

    when {
        pantalla == VERIFICAR -> PantallaVerificacion(cliente, onSalir = { pantalla = SALAS })
        pantalla.startsWith(IMAGEN) -> {
            val (sala, evento) = pantalla.removePrefix(IMAGEN).split('|', limit = 2)
            PantallaImagen(cliente, RoomId(sala), EventId(evento), onVolver = volver)
        }
        pantalla.startsWith(SALA) -> PantallaConversacion(
            cliente = cliente,
            sesion = sesion,
            idSala = RoomId(pantalla.removePrefix(SALA)),
            onVolver = volver,
            onAbrirImagen = { evento -> pantalla = IMAGEN + pantalla.removePrefix(SALA) + "|" + evento.full },
            saltarA = salto,
        )
        else -> PantallaSalas(
            cliente = cliente,
            sesion = sesion,
            onAbrir = { pantalla = SALA + it.full },
            onAbrirMensaje = { sala, evento ->
                salto = evento
                pantalla = SALA + sala.full
            },
            onVerificar = { pantalla = VERIFICAR },
            onCerrarSesion = { ambito.launch { sesion.salir() } },
        )
    }
}

@Composable
private fun PantallaFallo(mensaje: String, sesion: Sesion) {
    val ambito = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(mensaje, style = MaterialTheme.typography.titleMedium)
        Text(
            "Puedes cerrar la sesión y volver a entrar. Los mensajes cifrados se recuperan con la clave de recuperación.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = { ambito.launch { sesion.salir() } }) { Text("Cerrar sesión") }
    }
}
