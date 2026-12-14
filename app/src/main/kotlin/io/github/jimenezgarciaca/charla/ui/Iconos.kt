package io.github.jimenezgarciaca.charla.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

// Iconos de trazo propios (24 dp) para no depender de material-icons.
private fun icono(nombre: String, trazos: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = trazos,
        )
    }.build()

object Iconos {
    val Volver = icono("volver") {
        moveTo(19f, 12f); lineTo(5f, 12f)
        moveTo(11f, 18f); lineTo(5f, 12f); lineTo(11f, 6f)
    }
    val Buscar = icono("buscar") {
        moveTo(18f, 11f)
        arcTo(7f, 7f, 0f, true, true, 4f, 11f)
        arcTo(7f, 7f, 0f, true, true, 18f, 11f)
        moveTo(20f, 20f); lineTo(16f, 16f)
    }
    val Cerrar = icono("cerrar") {
        moveTo(6f, 6f); lineTo(18f, 18f)
        moveTo(18f, 6f); lineTo(6f, 18f)
    }
    val Mas = icono("mas") {
        moveTo(12f, 5f); lineTo(12f, 5.01f)
        moveTo(12f, 12f); lineTo(12f, 12.01f)
        moveTo(12f, 19f); lineTo(12f, 19.01f)
    }
    val Enviar = icono("enviar") {
        moveTo(4f, 12f); lineTo(20f, 4f); lineTo(14f, 20f); lineTo(11f, 13f); close()
    }
    val Candado = icono("candado") {
        moveTo(7f, 11f); lineTo(17f, 11f)
        arcTo(2f, 2f, 0f, false, true, 19f, 13f); lineTo(19f, 19f)
        arcTo(2f, 2f, 0f, false, true, 17f, 21f); lineTo(7f, 21f)
        arcTo(2f, 2f, 0f, false, true, 5f, 19f); lineTo(5f, 13f)
        arcTo(2f, 2f, 0f, false, true, 7f, 11f)
        moveTo(8f, 11f); lineTo(8f, 7f)
        arcTo(4f, 4f, 0f, false, true, 16f, 7f); lineTo(16f, 11f)
    }
}
