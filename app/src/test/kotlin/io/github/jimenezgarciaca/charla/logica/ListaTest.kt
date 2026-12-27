package io.github.jimenezgarciaca.charla.logica

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListaTest {
    private fun sala(n: Int): Flow<Flow<Flow<Int>>?> = flowOf((0 until n).asFlow().map { flowOf(it) })

    @Test
    fun cargaLaPaginaSinPausasYEnOrden() = runBlocking {
        val lista = withTimeout(2_000) { sala(500).enLista(MutableStateFlow(200)).first { it.size == 200 } }
        assertEquals((0 until 200).toList(), lista)
    }

    @Test
    fun noPasaDelMaximoHastaQueSube() = runBlocking {
        val maximo = MutableStateFlow(40)
        assertNull(withTimeoutOrNull(300) { sala(500).enLista(maximo).first { it.size > 40 } })
        maximo.value = 80
        assertEquals(80, withTimeout(2_000) { sala(500).enLista(maximo).first { it.size == 80 } }.size)
    }

    @Test
    fun seDetieneEnElPrimeroQueFalta() = runBlocking {
        val conHueco = flowOf((0 until 10).asFlow().map { i -> if (i == 3) emptyFlow() else flowOf(i) })
        assertNull(withTimeoutOrNull(300) { conHueco.enLista(MutableStateFlow(40)).first { it.size > 3 } })
    }

    @Test
    fun esperaAntesDeLaPrimeraPintura() {
        assertEquals(0L, esperaPintura(pintada = false, total = 25, listos = 20))
        assertEquals(250L, esperaPintura(pintada = false, total = 5, listos = 5))
        assertEquals(1_000L, esperaPintura(pintada = false, total = 5, listos = 4))
        assertEquals(0L, esperaPintura(pintada = true, total = 1, listos = 0))
    }
}
