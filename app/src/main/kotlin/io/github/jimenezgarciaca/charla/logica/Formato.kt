package io.github.jimenezgarciaca.charla.logica

import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// Lógica sin interfaz: se prueba con pruebas unitarias en CI.

private val ES = Locale.forLanguageTag("es-ES")
private val HORA = DateTimeFormatter.ofPattern("HH:mm", ES)
private val DIA_SEMANA = DateTimeFormatter.ofPattern("EEE", ES)
private val DIA_MES = DateTimeFormatter.ofPattern("d MMM", ES)
private val DIA_MES_ANIO = DateTimeFormatter.ofPattern("d MMM yyyy", ES)

/** Etiqueta de la lista de salas: hora si es hoy, «Ayer», día de la semana, o fecha. */
fun etiquetaFecha(instante: Instant, ahora: Instant, zona: ZoneId): String {
    val dia = instante.atZone(zona).toLocalDate()
    val hoy = ahora.atZone(zona).toLocalDate()
    val dias = ChronoUnit.DAYS.between(dia, hoy)
    return when {
        dias <= 0L -> HORA.format(instante.atZone(zona))
        dias == 1L -> "Ayer"
        dias < 7L -> DIA_SEMANA.format(dia).trimEnd('.')
        dia.year == hoy.year -> DIA_MES.format(dia).replace(".", "")
        else -> DIA_MES_ANIO.format(dia).replace(".", "")
    }
}

/** Hora de un mensaje dentro de la conversación. */
fun horaMensaje(instante: Instant, zona: ZoneId): String = HORA.format(instante.atZone(zona))

/** Separador de día en la conversación: «Hoy», «Ayer» o la fecha. */
fun separadorDia(dia: LocalDate, hoy: LocalDate): String = when (ChronoUnit.DAYS.between(dia, hoy)) {
    0L -> "Hoy"
    1L -> "Ayer"
    else -> if (dia.year == hoy.year) DIA_MES.format(dia).replace(".", "") else DIA_MES_ANIO.format(dia).replace(".", "")
}

/** Minúsculas y sin tildes, para buscar sin distinguir «Lucia» de «Lucía». */
fun normalizar(texto: String): String =
    Normalizer.normalize(texto, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(ES)
        .trim()

/** El buscador coincide si cada palabra de la consulta aparece en el nombre. */
fun coincide(nombre: String, consulta: String): Boolean {
    val palabras = normalizar(consulta).split(' ').filter { it.isNotEmpty() }
    if (palabras.isEmpty()) return true
    val n = normalizar(nombre)
    return palabras.all { n.contains(it) }
}

/** Inicial para el avatar: primera letra o cifra del nombre, sin «@» ni «#». */
fun inicial(nombre: String): String =
    nombre.firstOrNull { it.isLetterOrDigit() }?.uppercase(ES) ?: "?"

/** Parte local de un identificador de usuario: «@ana:example.org» → «ana». */
fun parteLocal(idUsuario: String): String =
    idUsuario.removePrefix("@").substringBefore(':').ifEmpty { idUsuario }

sealed interface Servidor {
    data class Valido(val url: String) : Servidor
    data class Invalido(val motivo: String) : Servidor
}

/**
 * Normaliza lo que se escribe en el campo «Servidor». Sin esquema se usa https.
 * Solo se admite https: el servidor está publicado en internet.
 */
fun normalizarServidor(entrada: String): Servidor {
    val t = entrada.trim().trimEnd('/')
    if (t.isEmpty()) return Servidor.Invalido("Escribe el servidor")
    if (t.startsWith("http://", ignoreCase = true)) return Servidor.Invalido("Solo se admiten conexiones https")
    val url = if (t.startsWith("https://", ignoreCase = true)) t else "https://$t"
    val host = url.substringAfter("://").substringBefore('/').substringBefore(':')
    if (host.isEmpty() || host.any { it.isWhitespace() } || !host.contains('.')) {
        return Servidor.Invalido("Servidor no válido")
    }
    return Servidor.Valido(url)
}

/**
 * Servidor que se deduce del usuario si se escribe completo: «@ana:example.org» → «example.org».
 * Devuelve null si el usuario no lleva servidor.
 */
fun servidorDeUsuario(usuario: String): String? {
    val t = usuario.trim()
    if (!t.startsWith("@") || !t.contains(':')) return null
    return t.substringAfter(':').ifEmpty { null }
}

/** Nombres en español de los 64 símbolos de la verificación SAS de Matrix, por índice. */
val NOMBRES_SAS = listOf(
    "Perro", "Gato", "León", "Caballo", "Unicornio", "Cerdo", "Elefante", "Conejo",
    "Panda", "Gallo", "Pingüino", "Tortuga", "Pez", "Pulpo", "Mariposa", "Flor",
    "Árbol", "Cactus", "Seta", "Globo terráqueo", "Luna", "Nube", "Fuego", "Plátano",
    "Manzana", "Fresa", "Maíz", "Pizza", "Tarta", "Corazón", "Cara sonriente", "Robot",
    "Sombrero", "Gafas", "Llave inglesa", "Papá Noel", "Pulgar arriba", "Paraguas", "Reloj de arena", "Reloj",
    "Regalo", "Bombilla", "Libro", "Lápiz", "Clip", "Tijeras", "Candado", "Llave",
    "Martillo", "Teléfono", "Bandera", "Tren", "Bicicleta", "Avión", "Cohete", "Trofeo",
    "Balón", "Guitarra", "Trompeta", "Campana", "Ancla", "Auriculares", "Carpeta", "Chincheta",
)

fun nombreSas(indice: Int): String = NOMBRES_SAS.getOrElse(indice) { "?" }
