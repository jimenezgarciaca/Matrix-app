package io.github.jimenezgarciaca.charla.datos

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.SystemClock
import io.github.jimenezgarciaca.charla.logica.hayQueBloquear
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Bloqueo de la interfaz con la huella o el bloqueo de pantalla del móvil (diálogo del sistema). Solo tapa la
 * interfaz: la sincronización y los avisos siguen funcionando con la app bloqueada.
 */
object Bloqueo {
    private const val AUTENTICADORES = BIOMETRIC_STRONG or DEVICE_CREDENTIAL

    private val estado = MutableStateFlow(false)
    val bloqueada: StateFlow<Boolean> = estado

    private var arrancada = false
    private var salida: Long? = null
    private var pidiendo: CancellationSignal? = null

    /** El móvil tiene PIN, patrón o contraseña (sin ellos tampoco hay huella). */
    private fun hayCredencial(context: Context): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    /** Al volver a la pantalla: bloquea si la app acaba de arrancar o ha estado fuera al menos un minuto. */
    fun alEntrar(context: Context) {
        val ahora = SystemClock.elapsedRealtime()
        if (hayQueBloquear(ahora, if (arrancada) salida else null, hayCredencial(context))) estado.value = true
        else if (!hayCredencial(context)) estado.value = false
        arrancada = true
    }

    fun alSalir() {
        salida = SystemClock.elapsedRealtime()
    }

    /** Abre el diálogo del sistema. [onFallo] recibe el motivo cuando no es una cancelación del usuario. */
    fun pedir(actividad: Activity, onFallo: (String) -> Unit) {
        if (pidiendo != null) return
        val cancelacion = CancellationSignal()
        pidiendo = cancelacion
        val dialogo = BiometricPrompt.Builder(actividad)
            .setTitle("Desbloquear Charla")
            .setAllowedAuthenticators(AUTENTICADORES)
            .build()
        runCatching {
            dialogo.authenticate(cancelacion, actividad.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    pidiendo = null
                    estado.value = false
                }

                override fun onAuthenticationError(codigo: Int, mensaje: CharSequence) {
                    pidiendo = null
                    if (codigo != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED && codigo != BiometricPrompt.BIOMETRIC_ERROR_CANCELED) {
                        onFallo(mensaje.toString())
                    }
                }
            })
        }.onFailure {
            pidiendo = null
            onFallo("No se ha podido abrir el desbloqueo")
        }
    }
}
