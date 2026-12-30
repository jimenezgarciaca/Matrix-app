package io.github.jimenezgarciaca.charla.logica

/** Topes de lo que se acepta de otra app: texto que cabe en un mensaje y archivos de una vez. */
const val MAX_TEXTO_COMPARTIDO = 20_000
const val MAX_COMPARTIDOS = 30

/** Imágenes que se envían como foto. Las demás (GIF, RAW, SVG…) van como archivo, sin tocarlas. */
private val FOTOS = setOf("image/jpeg", "image/jpg", "image/png", "image/webp", "image/heic", "image/heif", "image/avif")

fun esFoto(tipo: String?): Boolean = tipo?.substringBefore(';')?.trim()?.lowercase() in FOTOS

/**
 * Solo contenido entregado por otra app. Un `file://` o una dirección de los proveedores de la propia Charla haría
 * que la app leyera sus ficheros privados y los enviara en nombre de quien comparte.
 */
fun origenPermitido(esquema: String?, autoridad: String?, paquete: String): Boolean {
    if (esquema != "content") return false
    // La autoridad puede llevar delante el usuario de Android: «10@com.ejemplo».
    val limpia = autoridad.orEmpty().substringAfterLast('@').lowercase()
    val propio = paquete.lowercase()
    return limpia.isNotEmpty() && limpia != propio && !limpia.startsWith("$propio.")
}

/** «3 fotos», «informe.pdf», «2 fotos y 1 archivo». */
fun resumenAdjuntos(fotos: Int, archivos: List<String>): String {
    val f = when (fotos) {
        0 -> null
        1 -> "1 foto"
        else -> "$fotos fotos"
    }
    val a = when {
        archivos.isEmpty() -> null
        archivos.size == 1 && fotos == 0 -> archivos.first()
        archivos.size == 1 -> "1 archivo"
        else -> "${archivos.size} archivos"
    }
    return listOfNotNull(f, a).joinToString(" y ")
}

/** Texto compartido listo para el campo de escritura, detrás de lo que ya hubiera. */
fun unirTexto(escrito: String, compartido: String): String =
    if (escrito.isBlank()) compartido else escrito.trimEnd() + "\n" + compartido
