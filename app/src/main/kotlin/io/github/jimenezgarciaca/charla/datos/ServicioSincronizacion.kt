package io.github.jimenezgarciaca.charla.datos

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.jimenezgarciaca.charla.CharlaApp
import io.github.jimenezgarciaca.charla.logica.Actualizacion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Mantiene abierta la sincronización con la app fuera de pantalla y publica los avisos según llegan. */
class ServicioSincronizacion : Service() {
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sesion get() = (application as CharlaApp).sesion
    private var escuchando = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val tipo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        val iniciado = runCatching { ServiceCompat.startForeground(this, Avisos.ID_SERVICIO, Avisos.avisoServicio(this), tipo) }
            .onFailure { Log.w("Charla", "Servicio no iniciado: ${it.javaClass.simpleName}") }
            .isSuccess
        if (!iniciado || sesion.actualizacion.value != Actualizacion.AL_MOMENTO) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!escuchando) {
            escuchando = true
            sesion.servicioActivo(true)
            ambito.launch {
                sesion.estado.collectLatest { estado ->
                    when (estado) {
                        is EstadoSesion.Activa -> Avisos.escuchar(applicationContext, estado.cliente)
                        EstadoSesion.SinSesion -> stopSelf()
                        else -> Unit
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        ambito.cancel()
        if (escuchando) sesion.servicioActivo(false)
        super.onDestroy()
    }

    companion object {
        /** Lo inicia si está elegido «Al momento». Fuera de pantalla, Android puede negarlo: devuelve false. */
        fun iniciar(context: Context): Boolean = runCatching {
            ContextCompat.startForegroundService(context, Intent(context, ServicioSincronizacion::class.java))
        }.onFailure { Log.w("Charla", "No se pudo iniciar el servicio: ${it.javaClass.simpleName}") }.isSuccess

        fun parar(context: Context) {
            context.stopService(Intent(context, ServicioSincronizacion::class.java))
        }
    }
}

/** Tras reiniciar el móvil o actualizar la app, vuelve a iniciar el servicio si estaba elegido. */
class ArranqueServicio : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED && intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val sesion = (context.applicationContext as CharlaApp).sesion
        if (sesion.debeHaberServicio) ServicioSincronizacion.iniciar(context.applicationContext)
    }
}
