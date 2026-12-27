package io.github.jimenezgarciaca.charla.datos

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Si el móvil tiene una red con salida a internet (red por defecto del sistema). */
object Red {
    private val estado = MutableStateFlow(true)
    val hayRed: StateFlow<Boolean> = estado

    fun iniciar(context: Context) {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        runCatching {
            estado.value = cm.getNetworkCapabilities(cm.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capacidades: NetworkCapabilities) {
                    estado.value = capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }

                override fun onLost(network: Network) {
                    estado.value = false
                }
            })
        }
    }
}
