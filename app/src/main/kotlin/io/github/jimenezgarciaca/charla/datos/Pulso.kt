package io.github.jimenezgarciaca.charla.datos

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import io.github.jimenezgarciaca.charla.logica.milisDespierto
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Vigila las respuestas de la sincronización. Con el móvil en reposo, la respuesta del servidor despierta el
 * procesador; aquí se retiene unos segundos para que dé tiempo a descifrar, avisar y volver a preguntar.
 */
class Pulso(context: Context) : Interceptor {
    private val bloqueo = context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "charla:sincronizacion")
        .apply { setReferenceCounted(false) }

    /** Solo se retiene el procesador con el servicio activo y la app fuera de pantalla. */
    @Volatile
    var retener = false

    /** Momento de la última respuesta (reloj desde el arranque del móvil, que cuenta también el reposo). */
    val ultima = MutableStateFlow(SystemClock.elapsedRealtime())

    @Volatile
    var respuestas = 0
        private set

    @Volatile
    var huecoMaximo = 0L
        private set

    private var hasta = 0L

    /** Amplía la retención; una respuesta vacía no acorta la de un mensaje que aún se está procesando. */
    @Synchronized
    private fun retenerDurante(milis: Long) {
        val ahora = SystemClock.elapsedRealtime()
        if (!retener || ahora + milis <= hasta) return
        hasta = ahora + milis
        bloqueo.acquire(milis)
    }

    fun reiniciar() {
        ultima.value = SystemClock.elapsedRealtime()
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val respuesta = chain.proceed(chain.request())
        if (!chain.request().url.encodedPath.endsWith("/sync") || !respuesta.isSuccessful) return respuesta
        retenerDurante(milisDespierto(0))
        val bytes = respuesta.peekBody(TOPE).contentLength()
        retenerDurante(milisDespierto(bytes))
        val ahora = SystemClock.elapsedRealtime()
        huecoMaximo = maxOf(huecoMaximo, ahora - ultima.value)
        respuestas++
        ultima.value = ahora
        return respuesta
    }

    private companion object {
        const val TOPE = 1024L
    }
}
