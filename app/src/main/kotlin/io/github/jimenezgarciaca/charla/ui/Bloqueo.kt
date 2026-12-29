package io.github.jimenezgarciaca.charla.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.jimenezgarciaca.charla.datos.Bloqueo

/**
 * Con la app bloqueada, el contenido sigue montado (para volver a donde se estaba) pero invisible, sin accesibilidad
 * y tapado por la pantalla de bloqueo, que recibe los toques y el botón atrás.
 */
@Composable
fun ConBloqueo(actividad: Activity, contenido: @Composable () -> Unit) {
    val bloqueada by Bloqueo.bloqueada.collectAsState()
    val foco = LocalFocusManager.current
    LaunchedEffect(bloqueada) { if (bloqueada) foco.clearFocus(force = true) }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(if (bloqueada) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier)) {
            contenido()
        }
        if (bloqueada) PantallaBloqueo(actividad)
    }
}

/**
 * Si la app está bloqueada. Los menús y los diálogos van en ventanas propias, por encima de la pantalla de bloqueo:
 * no se muestran mientras lo esté.
 */
@Composable
fun conBloqueo(): Boolean = Bloqueo.bloqueada.collectAsState().value

@Composable
private fun PantallaBloqueo(actividad: Activity) {
    var error by remember { mutableStateOf<String?>(null) }
    val pedir = { error = null; Bloqueo.pedir(actividad) { error = it } }
    // El diálogo se abre solo una vez por bloqueo; si se cancela, queda el botón.
    LaunchedEffect(Unit) { pedir() }
    BackHandler { actividad.moveTaskToBack(true) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(72.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Iconos.Candado, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(36.dp))
            }
            Text("Charla está bloqueada", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                "Usa la huella o el bloqueo de pantalla del móvil para ver tus conversaciones.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
            Button(onClick = { pedir() }, modifier = Modifier.padding(top = 8.dp)) { Text("Desbloquear") }
        }
    }
}
