package io.github.jimenezgarciaca.charla.datos

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.IntentCompat
import io.github.jimenezgarciaca.charla.logica.MAX_COMPARTIDOS
import io.github.jimenezgarciaca.charla.logica.MAX_TEXTO_COMPARTIDO
import io.github.jimenezgarciaca.charla.logica.esFoto
import io.github.jimenezgarciaca.charla.logica.nombreSeguro
import io.github.jimenezgarciaca.charla.logica.origenPermitido
import io.github.jimenezgarciaca.charla.logica.resumenAdjuntos

class Adjunto(val uri: Uri, val nombre: String, val foto: Boolean)

/** Lo que otra app ha compartido con Charla. [sala] es la conversación elegida; nada se envía hasta pulsar enviar. */
data class Compartido(val texto: String, val adjuntos: List<Adjunto>, val sobran: Boolean = false, val sala: String? = null) {
    val resumen get() = resumenAdjuntos(adjuntos.count { it.foto }, adjuntos.filter { !it.foto }.map { it.nombre })
}

object Compartir {
    fun esCompartir(intent: Intent?): Boolean =
        (intent?.action == Intent.ACTION_SEND || intent?.action == Intent.ACTION_SEND_MULTIPLE) &&
            // Al volver desde la vista de apps recientes Android repite la última petición: ya se atendió.
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

    /** Lee la petición. Consulta a la app de origen: no llamar en el hilo de la interfaz. Null si no hay nada que enviar. */
    fun leer(context: Context, intent: Intent): Compartido? = runCatching {
        val texto = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty().trim().take(MAX_TEXTO_COMPARTIDO)
        val uris = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty().filterNotNull()
        } else {
            listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        }
        val validas = uris.filter { origenPermitido(it.scheme, it.authority, context.packageName) }.distinct()
        val adjuntos = validas.take(MAX_COMPARTIDOS).map { uri ->
            val resolver = context.contentResolver
            val tipo = runCatching { resolver.getType(uri) }.getOrNull()
            val nombre = runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }.getOrNull()
            Adjunto(uri, nombreSeguro(nombre), esFoto(tipo))
        }
        if (texto.isEmpty() && adjuntos.isEmpty()) null
        else Compartido(texto, adjuntos, sobran = validas.size > MAX_COMPARTIDOS)
    }.getOrNull()
}
