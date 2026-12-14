package io.github.jimenezgarciaca.charla.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.verification
import de.connect2x.trixnity.client.verification.ActiveDeviceVerification
import de.connect2x.trixnity.client.verification.ActiveSasVerificationMethod
import de.connect2x.trixnity.client.verification.ActiveSasVerificationState
import de.connect2x.trixnity.client.verification.ActiveVerificationState
import de.connect2x.trixnity.client.verification.SelfVerificationMethod
import de.connect2x.trixnity.client.verification.VerificationService.SelfVerificationMethods
import de.connect2x.trixnity.core.model.events.m.key.verification.VerificationMethod
import android.content.Intent
import android.os.Build
import androidx.compose.ui.platform.LocalContext
import io.github.jimenezgarciaca.charla.BuildConfig
import io.github.jimenezgarciaca.charla.logica.Diagnostico
import io.github.jimenezgarciaca.charla.logica.nombreSas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Las acciones de verificación envían eventos por red. No pueden ir en el ámbito
 * de la pantalla: al cambiar el estado cambia la pantalla, Compose cancela ese
 * ámbito y el envío se corta a medias (el otro extremo se queda esperando).
 */
private val ambitoVerificacion = CoroutineScope(SupervisorJob() + Dispatchers.Default)

private fun accion(nombre: String, bloque: suspend () -> Unit) {
    ambitoVerificacion.launch {
        runCatching { bloque() }.onFailure { Diagnostico.anotar("Error en «$nombre»: ${it.javaClass.name}") }
    }
}

@Composable
fun PantallaVerificacion(cliente: MatrixClient, onSalir: () -> Unit) {
    val metodos by remember(cliente) { cliente.verification.getSelfVerificationMethods() }.collectAsState(null)
    val activa by cliente.verification.activeDeviceVerification.collectAsState()

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text("Verificar esta sesión", style = MaterialTheme.typography.headlineSmall)
        LaunchedEffect(metodos) { Diagnostico.anotar("Métodos: ${describir(metodos)}") }
        LaunchedEffect(activa) { Diagnostico.anotar(if (activa == null) "Sin verificación activa" else "Verificación activa") }
        val a = activa
        if (a != null) {
            VerificacionEnCurso(a, onSalir)
            Informe()
            return@Column
        }
        when (val m = metodos) {
            SelfVerificationMethods.AlreadyCrossSigned -> {
                Text("Esta sesión ya está verificada.", style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onSalir) { Text("Volver") }
            }
            SelfVerificationMethods.NoCrossSigningEnabled -> {
                Text(
                    "La cuenta no tiene configurada la firma cruzada. Configúrala desde Element y vuelve aquí.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                TextButton(onClick = onSalir) { Text("Volver") }
            }
            is SelfVerificationMethods.CrossSigningEnabled -> Metodos(m.methods, onSalir)
            else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator()
                Text("Preparando la verificación…")
            }
        }
        Informe()
    }
}

/** Informe de diagnóstico: estados de la verificación, sin datos personales. */
@Composable
private fun Informe() {
    val context = LocalContext.current
    TextButton(onClick = {
        val cuerpo = buildString {
            appendLine("Charla ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE}")
            appendLine()
            append(Diagnostico.texto())
        }
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Charla: informe de verificación")
            putExtra(Intent.EXTRA_TEXT, cuerpo)
        }
        context.startActivity(Intent.createChooser(envio, "Compartir informe"))
    }) { Text("Compartir informe de diagnóstico") }
}

private fun describir(m: SelfVerificationMethods?): String = when (m) {
    null -> "cargando"
    SelfVerificationMethods.AlreadyCrossSigned -> "ya verificada"
    SelfVerificationMethods.NoCrossSigningEnabled -> "sin firma cruzada"
    is SelfVerificationMethods.PreconditionsNotMet -> "condiciones previas (${m.reasons.size})"
    is SelfVerificationMethods.CrossSigningEnabled -> "firma cruzada: " + m.methods.joinToString(", ") {
        when (it) {
            is SelfVerificationMethod.CrossSignedDeviceVerification -> "otra sesión"
            is SelfVerificationMethod.AesHmacSha2RecoveryKey -> "clave"
            is SelfVerificationMethod.AesHmacSha2RecoveryKeyWithPbkdf2Passphrase -> "frase"
        }
    }
}

private fun describir(e: ActiveVerificationState): String = when (e) {
    is ActiveVerificationState.OwnRequest -> "Petición propia enviada"
    is ActiveVerificationState.TheirRequest -> "Petición recibida"
    is ActiveVerificationState.Ready -> "Aceptada; métodos comunes: " +
        e.methods.joinToString(", ") { if (it is VerificationMethod.Sas) "sas" else "otro" }
    is ActiveVerificationState.Start -> "Inicio de método: " + if (e.method is ActiveSasVerificationMethod) "sas" else "otro"
    is ActiveVerificationState.WaitForDone -> "Esperando fin (propio=${e.isOurOwn})"
    ActiveVerificationState.Done -> "Terminada"
    is ActiveVerificationState.Cancel ->
        "Cancelada (propia=${e.isOurOwn}, código=${e.content.code.value}, motivo=${Diagnostico.recortar(e.content.reason)})"
    ActiveVerificationState.AcceptedByOtherDevice -> "Atendida por otra sesión"
    else -> "Estado indefinido"
}

private fun describir(s: ActiveSasVerificationState): String = when (s) {
    is ActiveSasVerificationState.OwnSasStart -> "SAS: inicio propio enviado"
    is ActiveSasVerificationState.TheirSasStart -> "SAS: inicio recibido"
    is ActiveSasVerificationState.Accept -> "SAS: aceptado (propio=${s.isOurOwn})"
    is ActiveSasVerificationState.WaitForKeys -> "SAS: esperando claves (propio=${s.isOurOwn})"
    is ActiveSasVerificationState.ComparisonByUser -> "SAS: símbolos mostrados"
    ActiveSasVerificationState.WaitForMacs -> "SAS: esperando confirmación (MAC)"
}

@Composable
private fun Metodos(metodos: Set<SelfVerificationMethod>, onSalir: () -> Unit) {
    val otraSesion = metodos.filterIsInstance<SelfVerificationMethod.CrossSignedDeviceVerification>().firstOrNull()
    val clave = metodos.filterIsInstance<SelfVerificationMethod.AesHmacSha2RecoveryKey>().firstOrNull()
    val frase = metodos.filterIsInstance<SelfVerificationMethod.AesHmacSha2RecoveryKeyWithPbkdf2Passphrase>().firstOrNull()
    var entrada by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var comprobando by remember { mutableStateOf(false) }

    Text(
        "Sin verificar no puedes leer los mensajes cifrados anteriores a este inicio de sesión.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (otraSesion != null) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Con otra sesión abierta", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Se envía una solicitud a tus otras sesiones. Acéptala en Element u otra app y compara los símbolos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        Diagnostico.anotar("Usuario: enviar solicitud")
                        accion("enviar solicitud") {
                            val fallo = otraSesion.createDeviceVerification().exceptionOrNull()
                            if (fallo != null) Diagnostico.anotar("Error al enviar solicitud: ${fallo.javaClass.name}")
                            error = fallo?.let { "No se ha podido enviar la solicitud" }
                        }
                    },
                    modifier = Modifier.align(Alignment.End),
                ) { Text("Enviar solicitud") }
            }
        }
    }

    if (clave != null || frase != null) {
        OutlinedCard(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Con la clave de recuperación", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = entrada,
                    onValueChange = { entrada = it; error = null },
                    label = { Text(if (frase != null) "Clave o frase de recuperación" else "Clave de recuperación") },
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 16.sp),
                    // Tipo contraseña: el teclado no aprende ni sugiere la clave de recuperación.
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth(),
                )
                FilledTonalButton(
                    onClick = {
                        comprobando = true
                        error = null
                        val texto = entrada.trim()
                        Diagnostico.anotar("Usuario: usar clave de recuperación")
                        accion("clave de recuperación") {
                            val ok = (clave?.verify(texto)?.isSuccess == true) || (frase?.verify(texto)?.isSuccess == true)
                            Diagnostico.anotar(if (ok) "Clave de recuperación aceptada" else "Clave de recuperación rechazada")
                            comprobando = false
                            if (ok) entrada = "" else error = "La clave no es correcta"
                        }
                    },
                    enabled = entrada.isNotBlank() && !comprobando,
                    modifier = Modifier.align(Alignment.End),
                ) { Text(if (comprobando) "Comprobando…" else "Usar clave") }
            }
        }
    }

    if (otraSesion == null && clave == null && frase == null) {
        Text(
            "No hay otra sesión ni copia de claves con la que verificar. Abre Element en otro dispositivo.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }

    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    TextButton(onClick = onSalir, modifier = Modifier.fillMaxWidth()) { Text("Ahora no") }
}

@Composable
private fun VerificacionEnCurso(verificacion: ActiveDeviceVerification, onSalir: () -> Unit) {
    val estado by verificacion.state.collectAsState()
    LaunchedEffect(estado) { Diagnostico.anotar(describir(estado)) }
    val cancelar: () -> Unit = { Diagnostico.anotar("Usuario: cancelar"); accion("cancelar") { verificacion.cancel() } }

    when (val e = estado) {
        is ActiveVerificationState.OwnRequest -> {
            Espera("Acepta la solicitud en tu otra sesión.")
            TextButton(onClick = cancelar) { Text("Cancelar") }
        }
        is ActiveVerificationState.TheirRequest -> {
            Text("Otra de tus sesiones quiere verificar esta.", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = cancelar) { Text("Rechazar") }
                Button(onClick = { Diagnostico.anotar("Usuario: aceptar petición"); accion("aceptar petición") { e.ready() } }) { Text("Aceptar") }
            }
        }
        is ActiveVerificationState.Ready -> {
            Text(
                "Solicitud aceptada. Inicia la comparación en la otra sesión o aquí, solo en una de las dos.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = cancelar) { Text("Cancelar") }
                Button(onClick = {
                    Diagnostico.anotar("Usuario: comparar símbolos")
                    accion("iniciar SAS") { e.start(VerificationMethod.Sas) }
                }) { Text("Comparar símbolos") }
            }
        }
        is ActiveVerificationState.Start -> {
            val metodo = e.method
            if (metodo is ActiveSasVerificationMethod) Sas(metodo, cancelar) else Espera("Método de verificación no compatible.")
        }
        is ActiveVerificationState.WaitForDone -> Espera("Esperando a la otra sesión…")
        ActiveVerificationState.Done -> {
            Text("Sesión verificada. Los mensajes cifrados se irán descifrando.", style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onSalir) { Text("Continuar") }
        }
        is ActiveVerificationState.Cancel -> {
            Text("Verificación cancelada.", style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onSalir) { Text("Volver") }
        }
        ActiveVerificationState.AcceptedByOtherDevice -> {
            Text("Otra sesión ha atendido la solicitud.", style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onSalir) { Text("Volver") }
        }
        else -> Espera("Preparando…")
    }
}

@Composable
private fun Sas(metodo: ActiveSasVerificationMethod, cancelar: () -> Unit) {
    val estado by metodo.state.collectAsState()
    LaunchedEffect(estado) { Diagnostico.anotar(describir(estado)) }
    when (val s = estado) {
        is ActiveSasVerificationState.TheirSasStart -> {
            LaunchedEffect(s) { accion("aceptar SAS") { s.accept() } }
            Espera("Calculando los símbolos…")
        }
        is ActiveSasVerificationState.ComparisonByUser -> {
            Text("Comprueba que en la otra sesión salen los mismos símbolos, en el mismo orden.", style = MaterialTheme.typography.bodyLarge)
            s.emojis.chunked(4).forEach { fila ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    fila.forEach { (indice, simbolo) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(4.dp)) {
                            Text(simbolo, fontSize = 36.sp)
                            Text(nombreSas(indice), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { Diagnostico.anotar("Usuario: no coinciden"); accion("no coinciden") { s.noMatch() } }) { Text("No coinciden") }
                Button(onClick = { Diagnostico.anotar("Usuario: coinciden"); accion("coinciden") { s.match() } }) { Text("Coinciden") }
            }
        }
        else -> {
            Espera("Intercambiando claves…")
            TextButton(onClick = cancelar) { Text("Cancelar") }
        }
    }
}

@Composable
private fun Espera(texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator()
        Text(texto, style = MaterialTheme.typography.bodyLarge)
    }
}
