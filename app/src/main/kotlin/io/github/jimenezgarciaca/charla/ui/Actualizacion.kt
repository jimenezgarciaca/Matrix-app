package io.github.jimenezgarciaca.charla.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.jimenezgarciaca.charla.BuildConfig
import io.github.jimenezgarciaca.charla.datos.Sesion
import io.github.jimenezgarciaca.charla.logica.Actualizacion
import io.github.jimenezgarciaca.charla.logica.Diagnostico

private fun sinAhorroDeBateria(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

/** Cuándo se reciben los mensajes con la app fuera de pantalla. */
@SuppressLint("BatteryLife") // Mensajería sin push: el servicio necesita red en reposo.
@Composable
fun DialogoActualizacion(sesion: Sesion, onCerrar: () -> Unit) {
    val context = LocalContext.current
    val modo by sesion.actualizacion.collectAsState()
    var exenta by remember { mutableStateOf(sinAhorroDeBateria(context)) }
    val peticion = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        exenta = sinAhorroDeBateria(context)
    }
    val pedir = {
        runCatching {
            peticion.launch(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))
        }
        Unit
    }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Actualización") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Opcion("Al momento", "Conexión permanente, con una notificación fija. Gasta más batería.", modo == Actualizacion.AL_MOMENTO) {
                    sesion.elegirActualizacion(Actualizacion.AL_MOMENTO)
                    if (!exenta) pedir()
                }
                Opcion("Cada 15 minutos", "Android la retrasa más con el móvil en reposo.", modo == Actualizacion.PERIODICA) {
                    sesion.elegirActualizacion(Actualizacion.PERIODICA)
                }
                if (modo == Actualizacion.AL_MOMENTO && !exenta) {
                    Text(
                        "Charla sigue sujeta al ahorro de batería: con el móvil en reposo los mensajes llegarán tarde.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    TextButton(onClick = pedir) { Text("Quitar la restricción") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } },
    )
}

@Composable
private fun Opcion(titulo: String, detalle: String, elegida: Boolean, onElegir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = elegida, role = Role.RadioButton, onClick = onElegir).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = elegida, onClick = null)
        Column {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Informe de diagnóstico con la hoja de compartir: estados y duraciones, sin contenido ni identificadores. */
fun compartirInforme(context: Context, sesion: Sesion) {
    val cuerpo = buildString {
        appendLine("Charla ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE}")
        appendLine(
            "Actualización: ${sesion.actualizacion.value.clave} · servicio ${if (sesion.servicio) "activo" else "parado"}" +
                " · ahorro de batería ${if (sinAhorroDeBateria(context)) "quitado" else "aplicado"}",
        )
        appendLine("Sincronización: ${sesion.pulso.respuestas} respuestas, hueco máximo ${sesion.pulso.huecoMaximo / 1000} s")
        appendLine()
        append(Diagnostico.texto())
    }
    val envio = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Charla: informe de diagnóstico")
        putExtra(Intent.EXTRA_TEXT, cuerpo)
    }
    context.startActivity(Intent.createChooser(envio, "Compartir informe"))
}
