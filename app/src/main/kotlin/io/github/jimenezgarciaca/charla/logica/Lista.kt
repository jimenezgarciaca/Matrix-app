package io.github.jimenezgarciaca.charla.logica

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** Mensajes que bastan para llenar la pantalla en la primera pintura. */
const val PRIMERA_PINTURA = 20

/**
 * Convierte los mensajes que entrega Trixnity (un flujo de flujos, del más reciente al más antiguo) en una lista que
 * crece hasta [maximo]. Sustituye a `toFlowList` + `flatten`, que avanzaban a unos 200 ms por mensaje. Si la lectura
 * va más deprisa que la pantalla, solo se entrega la última lista.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T : Any> Flow<Flow<Flow<T>>?>.enLista(maximo: StateFlow<Int>): Flow<List<T>> = flatMapLatest { interior ->
    if (interior == null) return@flatMapLatest flowOf(emptyList())
    channelFlow {
        val huecos = ArrayList<T?>()
        val cambios = Channel<Unit>(Channel.CONFLATED)
        launch {
            interior.collect { mensaje ->
                val i = synchronized(huecos) { huecos.add(null); huecos.lastIndex }
                launch {
                    mensaje.collect { valor ->
                        synchronized(huecos) { huecos[i] = valor }
                        cambios.trySend(Unit)
                    }
                }
                maximo.first { it > i + 1 }
            }
        }
        for (c in cambios) {
            // Solo hasta el primero que falta: la lista nunca tiene saltos.
            send(synchronized(huecos) { huecos.takeWhile { it != null }.filterNotNull() })
        }
    }.conflate()
}

/**
 * Cuánto esperar antes de mostrar una lista por si llega otra más completa. [listos] son los mensajes ya descifrados
 * desde el más reciente. Tras la primera pintura solo se agrupan cambios muy seguidos.
 */
fun esperaPintura(pintada: Boolean, total: Int, listos: Int): Long = when {
    pintada || listos >= PRIMERA_PINTURA -> 0L
    listos == total -> 250L
    else -> 1_000L
}
