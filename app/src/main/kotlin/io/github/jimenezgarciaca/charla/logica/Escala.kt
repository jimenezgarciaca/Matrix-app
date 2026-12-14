package io.github.jimenezgarciaca.charla.logica

import kotlin.math.max
import kotlin.math.roundToInt

/** Mayor potencia de 2 que reduce la imagen sin dejar el lado mayor por debajo de [maximo]. */
fun muestreo(ancho: Int, alto: Int, maximo: Int): Int {
    val mayor = max(ancho, alto)
    var n = 1
    while (mayor / (n * 2) >= maximo) n *= 2
    return n
}

/** Tamaño con el lado mayor limitado a [maximo], conservando la proporción. No amplía. */
fun ajustar(ancho: Int, alto: Int, maximo: Int): Pair<Int, Int> {
    val mayor = max(ancho, alto)
    if (mayor <= maximo || mayor <= 0) return ancho to alto
    val f = maximo.toDouble() / mayor
    return max(1, (ancho * f).roundToInt()) to max(1, (alto * f).roundToInt())
}

/** Proporción ancho/alto para reservar el hueco de una imagen; 4:3 si no se conoce. Limitada para no ocupar media pantalla. */
fun proporcion(ancho: Int?, alto: Int?): Float {
    if (ancho == null || alto == null || ancho <= 0 || alto <= 0) return 4f / 3f
    return (ancho.toFloat() / alto).coerceIn(0.6f, 2.2f)
}
