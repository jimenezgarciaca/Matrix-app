package io.github.jimenezgarciaca.charla.logica

import java.net.URI
import java.net.URLDecoder
import java.text.Normalizer
import java.util.Locale

/** Formato HTML de Matrix. */
const val FORMATO_HTML = "org.matrix.custom.html"

/** Mención elegida en el campo de texto: el nombre tal como se insertó y el usuario. */
data class Mencion(val nombre: String, val usuario: String)

/** Mensaje listo para enviar: texto plano, HTML (si hay formato o menciones) y usuarios mencionados. */
data class Saliente(val cuerpo: String, val html: String?, val mencionados: Set<String>)

private const val ABRE = ''
private const val CIERRA = ''
private val LETRA = "[\\p{L}\\p{N}]"
private val ENLACE_MD = Regex("\\[([^\\]\\n]+)]\\(((?:https://|http://|mailto:)[^\\s)]+)\\)")
private val URL = Regex("https?://[^\\s<>\"]+")
private val NEGRITA = Regex("\\*\\*(?=\\S)(.+?)(?<=\\S)\\*\\*")
private val CURSIVA_ASTERISCO = Regex("(?<![*\\p{L}\\p{N}])\\*(?=\\S)([^*\\n]+?)(?<=\\S)\\*(?![*\\p{L}\\p{N}])")
private val CURSIVA_GUION = Regex("(?<!$LETRA)_(?=\\S)([^_\\n]+?)(?<=\\S)_(?!$LETRA)")

fun escaparHtml(texto: String): String = buildString(texto.length) {
    for (c in texto) when (c) {
        '&' -> append("&amp;")
        '<' -> append("&lt;")
        '>' -> append("&gt;")
        '"' -> append("&quot;")
        '\'' -> append("&#39;")
        else -> append(c)
    }
}

/** Quita de una dirección la puntuación final que no suele formar parte de ella. */
private fun recortarUrl(url: String): String = url.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '\'', '"')

/**
 * Convierte el texto escrito en un mensaje: `**negrita**`, `*cursiva*` o `_cursiva_`, `[texto](https://…)` y
 * menciones. Las direcciones sueltas se enlazan si el mensaje lleva HTML. Si no hay formato ni menciones, no se
 * genera HTML. Todo el texto del usuario se escapa.
 */
fun prepararSaliente(texto: String, menciones: List<Mencion>): Saliente {
    val trozos = mutableListOf<String>()
    fun guardar(html: String): String {
        trozos += html
        return "$ABRE${trozos.size - 1}$CIERRA"
    }
    // Los caracteres reservados no pueden venir del usuario.
    var t = texto.replace(ABRE, ' ').replace(CIERRA, ' ')
    var conFormato = false

    val mencionados = linkedSetOf<String>()
    for (m in menciones.distinctBy { it.usuario }.sortedByDescending { it.nombre.length }) {
        if (m.nombre.isBlank()) continue
        val patron = Regex("(?<!$LETRA)" + Regex.escape(m.nombre) + "(?!$LETRA)")
        if (!patron.containsMatchIn(t)) continue
        mencionados += m.usuario
        conFormato = true
        t = patron.replace(t) { guardar("<a href=\"https://matrix.to/#/${escaparHtml(m.usuario)}\">${escaparHtml(m.nombre)}</a>") }
    }
    t = ENLACE_MD.replace(t) {
        conFormato = true
        guardar("<a href=\"${escaparHtml(it.groupValues[2])}\">${escaparHtml(it.groupValues[1])}</a>")
    }
    t = URL.replace(t) {
        val url = recortarUrl(it.value)
        val resto = it.value.substring(url.length)
        guardar("<a href=\"${escaparHtml(url)}\">${escaparHtml(url)}</a>") + resto
    }
    var html = escaparHtml(t)
    val antes = html
    html = NEGRITA.replace(html) { "<strong>${it.groupValues[1]}</strong>" }
    html = CURSIVA_ASTERISCO.replace(html) { "<em>${it.groupValues[1]}</em>" }
    html = CURSIVA_GUION.replace(html) { "<em>${it.groupValues[1]}</em>" }
    if (html != antes) conFormato = true
    if (!conFormato) return Saliente(texto, null, emptySet())

    html = html.replace("\n", "<br>")
    html = Regex("$ABRE(\\d+)$CIERRA").replace(html) { trozos[it.groupValues[1].toInt()] }
    return Saliente(texto, html, mencionados)
}

/**
 * HTML recibido, preparado para mostrarlo: sin la cita heredada (`mx-reply`), sin imágenes y con un tamaño
 * máximo. Si queda vacío, null (se muestra el texto plano).
 */
fun prepararHtmlRecibido(html: String, maximo: Int = 20_000): String? {
    if (html.length > maximo) return null
    val limpio = html
        .replace(Regex("(?is)<mx-reply>.*?</mx-reply>"), "")
        .replace(Regex("(?is)<img\\b[^>]*>"), "")
        .trim()
    return limpio.ifEmpty { null }
}

/** Usuario de un enlace de mención (`https://matrix.to/#/@ana:example.com`), o null si no lo es. */
fun usuarioDeEnlace(url: String): String? {
    val prefijo = "https://matrix.to/#/"
    if (!url.startsWith(prefijo)) return null
    val id = runCatching { URLDecoder.decode(url.removePrefix(prefijo).substringBefore('?'), "UTF-8") }.getOrNull() ?: return null
    return id.takeIf { it.startsWith("@") && it.contains(':') }
}

/** Enlaces que se pueden abrir al tocarlos. */
fun enlaceAbrible(url: String): Boolean =
    url.startsWith("https://", ignoreCase = true) || url.startsWith("mailto:", ignoreCase = true)

private val PARECE_DIRECCION = Regex("^(?:https?://)?((?:[\\p{L}\\p{N}-]+\\.)+\\p{L}{2,})(?:[/:?#].*)?$", RegexOption.IGNORE_CASE)

/** El texto de un enlace parece la dirección de un sitio, pero el enlace lleva a otro. */
fun enlaceEnganoso(texto: String, url: String): Boolean {
    val visto = PARECE_DIRECCION.find(texto.trim())?.groupValues?.get(1)?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return false
    val destino = runCatching { URI(url).host }.getOrNull()?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return true
    return visto != destino
}

/** Direcciones sueltas de un texto plano, con su posición, para enlazarlas al mostrarlo. */
fun direcciones(texto: String): List<Pair<IntRange, String>> =
    URL.findAll(texto).map {
        val url = recortarUrl(it.value)
        (it.range.first until it.range.first + url.length) to url
    }.filter { it.second.startsWith("https://", ignoreCase = true) }.toList()

/** Si el cursor está justo después de `@algo`, la posición de la `@` y lo escrito tras ella. */
fun consultaMencion(texto: String, cursor: Int): Pair<Int, String>? {
    if (cursor < 1 || cursor > texto.length) return null
    val antes = texto.substring(0, cursor)
    val m = Regex("(?:^|\\s)@([^\\s@]{0,40})$").find(antes) ?: return null
    val inicio = cursor - m.groupValues[1].length - 1
    return inicio to m.groupValues[1]
}

/** Sustituye `@consulta` por el nombre elegido seguido de un espacio. Devuelve el texto y el nuevo cursor. */
fun insertarMencion(texto: String, cursor: Int, inicio: Int, nombre: String): Pair<String, Int> {
    val nuevo = texto.substring(0, inicio) + nombre + " " + texto.substring(cursor)
    return nuevo to (inicio + nombre.length + 1)
}

/** Letra sin tilde ni mayúscula, una por una (el resultado mide lo mismo que el original). */
fun plegar(texto: String): String = buildString(texto.length) {
    for (c in texto) {
        val base = Normalizer.normalize(c.toString(), Normalizer.Form.NFD).firstOrNull() ?: c
        append(base.lowercaseChar())
    }
}

/** Palabras de la consulta, ya plegadas. */
fun palabrasConsulta(consulta: String): List<String> =
    plegar(consulta).split(Regex("\\s+")).filter { it.isNotEmpty() }.distinct().take(5)

/** Patrón `LIKE` de una palabra, con los comodines escapados (con `\`). */
fun patronLike(palabra: String): String =
    "%" + palabra.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

/** Fragmento del texto alrededor de la primera coincidencia, con la posición de esta dentro del fragmento. */
fun fragmento(texto: String, palabras: List<String>, ancho: Int = 90): Pair<String, IntRange?> {
    val plano = texto.replace(Regex("\\s+"), " ").trim()
    val plegado = plegar(plano)
    val (pos, largo) = palabras.map { plegado.indexOf(it) to it.length }.filter { it.first >= 0 }.minByOrNull { it.first }
        ?: return (if (plano.length <= ancho) plano else plano.take(ancho - 1) + "…") to null
    if (plano.length <= ancho) return plano to (pos until pos + largo)
    val inicio = (pos - ancho / 3).coerceIn(0, (plano.length - ancho).coerceAtLeast(0))
    val fin = (inicio + ancho).coerceAtMost(plano.length)
    val prefijo = if (inicio > 0) "…" else ""
    val sufijo = if (fin < plano.length) "…" else ""
    val trozo = prefijo + plano.substring(inicio, fin) + sufijo
    val desde = pos - inicio + prefijo.length
    return trozo to (desde until desde + largo)
}

/** Para comparar nombres en las sugerencias de menciones. */
fun coincideMiembro(nombre: String, usuario: String, consulta: String): Boolean {
    if (consulta.isEmpty()) return true
    val q = plegar(consulta)
    return plegar(nombre).split(' ').any { it.startsWith(q) } || plegar(nombre).startsWith(q) ||
        usuario.lowercase(Locale.ROOT).removePrefix("@").startsWith(q)
}
