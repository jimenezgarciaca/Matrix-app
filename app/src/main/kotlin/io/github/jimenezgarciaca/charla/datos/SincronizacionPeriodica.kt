package io.github.jimenezgarciaca.charla.datos

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import de.connect2x.trixnity.client.notification
import io.github.jimenezgarciaca.charla.CharlaApp
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Trabajo periódico: con la app fuera de pantalla, sincroniza una vez, deja que
 * Trixnity calcule las notificaciones (descifrando lo que pueda) y publica los avisos.
 */
class SincronizacionPeriodica(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val sesion = (applicationContext as CharlaApp).sesion
        // Con la app en pantalla ya hay sincronización continua.
        if (sesion.visible) return Result.success()
        val estado = withTimeoutOrNull(30.seconds) { sesion.estado.first { it !is EstadoSesion.Cargando } }
        val cliente = (estado as? EstadoSesion.Activa)?.cliente ?: return Result.success()
        if (sesion.visible) return Result.success()
        // Con «Al momento», el servicio ya sincroniza y avisa: aquí solo se comprueba que sigue vivo.
        if (sesion.comprobarServicio()) return Result.success()
        // Si el servicio tiene abierta la sincronización, una segunda petición no arreglaría nada.
        if (sesion.servicio) return Result.success()

        val sincronizado = withTimeoutOrNull(90.seconds) {
            runCatching {
                cliente.syncOnce().getOrThrow()
                cliente.notification.processPending()
            }.isSuccess
        }
        if (sincronizado != true) Log.w("Charla", "Sincronización periódica incompleta")
        runCatching { Avisos.actualizar(applicationContext, cliente) }
            .onFailure { Log.w("Charla", "No se pudieron actualizar los avisos: ${it.javaClass.simpleName}") }
        return Result.success()
    }
}
