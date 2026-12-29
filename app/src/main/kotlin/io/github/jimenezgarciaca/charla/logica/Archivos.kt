package io.github.jimenezgarciaca.charla.logica

import java.util.Locale

/** Tope propio de subida y descarga de archivos. */
const val MAX_ARCHIVO = 50L * 1024 * 1024

/** Límite de subida: el del servidor si es menor que el propio. */
fun limiteSubida(servidor: Long?): Long =
    if (servidor == null || servidor <= 0) MAX_ARCHIVO else minOf(servidor, MAX_ARCHIVO)

/**
 * Nombre de archivo seguro para guardarlo en disco: solo el último segmento de la ruta, sin caracteres de control,
 * sin marcas de dirección del texto (con ellas «facturaexe.pdf» puede ser un .exe)
 * ni reservados, sin puntos ni espacios en los extremos y de 120 caracteres como mucho (se conserva la extensión).
 */
fun nombreSeguro(nombre: String?, porDefecto: String = "archivo"): String {
    val ultimo = nombre.orEmpty().substringAfterLast('/').substringAfterLast('\\')
    val limpio = ultimo.filter { it >= ' ' && it != '\u007f' && !it.category.esFormato && it !in "<>:\"|?*" }.trim(' ', '.')
    if (limpio.isEmpty()) return porDefecto
    if (limpio.length <= 120) return limpio
    val ext = extensionDe(limpio)
    return if (ext.isEmpty() || ext.length > 10) limpio.take(120)
    else limpio.take(120 - ext.length - 1).trimEnd(' ', '.') + "." + ext
}

private val CharCategory.esFormato get() = this == CharCategory.FORMAT

/** Extensión sin el punto, tal como viene; vacía si no hay. */
fun extensionDe(nombre: String): String {
    val punto = nombre.lastIndexOf('.')
    return if (punto <= 0 || punto == nombre.length - 1) "" else nombre.substring(punto + 1)
}

/** Etiqueta corta para el icono del archivo: la extensión en mayúsculas, hasta 4 letras. */
fun etiquetaExtension(nombre: String): String {
    val ext = extensionDe(nombre)
    return if (ext.isEmpty() || ext.length > 4 || !ext.all { it.isLetterOrDigit() }) "" else ext.uppercase(Locale.ROOT)
}

/** Tamaño en español: «812 B», «245 KB», «1,2 MB». */
fun tamanoLegible(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${kb.toLong().coerceAtLeast(1)} KB"
    val mb = kb / 1024.0
    val texto = if (mb < 10) String.format(Locale.ROOT, "%.1f", mb).replace('.', ',') else mb.toLong().toString()
    return "$texto MB"
}

/** Fichero de una caché en disco, para decidir qué borrar. */
data class FicheroCache(val nombre: String, val modificado: Long, val tamano: Long)

/**
 * Qué borrar de una caché: lo que lleva más de [maxEdad] milisegundos sin tocar y, si aun así se pasa de
 * [maxTotal] bytes, lo más antiguo hasta quedar por debajo.
 */
fun seleccionarParaBorrar(ficheros: List<FicheroCache>, ahora: Long, maxEdad: Long, maxTotal: Long): List<FicheroCache> {
    val (viejos, recientes) = ficheros.partition { ahora - it.modificado > maxEdad }
    var total = recientes.sumOf { it.tamano }
    val extra = mutableListOf<FicheroCache>()
    for (f in recientes.sortedBy { it.modificado }) {
        if (total <= maxTotal) break
        extra += f
        total -= f.tamano
    }
    return viejos + extra
}
