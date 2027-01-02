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
    val Responder = icono("responder") {
        moveTo(10f, 9f); lineTo(4f, 14f); lineTo(10f, 19f)
        moveTo(4f, 14f); lineTo(15f, 14f)
        arcTo(5f, 5f, 0f, false, false, 20f, 9f)
        lineTo(20f, 5f)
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
    val Imagen = icono("imagen") {
        moveTo(6f, 3f); lineTo(18f, 3f)
        arcTo(3f, 3f, 0f, false, true, 21f, 6f); lineTo(21f, 18f)
        arcTo(3f, 3f, 0f, false, true, 18f, 21f); lineTo(6f, 21f)
        arcTo(3f, 3f, 0f, false, true, 3f, 18f); lineTo(3f, 6f)
        arcTo(3f, 3f, 0f, false, true, 6f, 3f)
        moveTo(11f, 9f)
        arcTo(2f, 2f, 0f, true, true, 7f, 9f)
        arcTo(2f, 2f, 0f, true, true, 11f, 9f)
        moveTo(21f, 15f); lineTo(16f, 10f); lineTo(5f, 21f)
    }
    val Clip = icono("clip") {
        moveTo(21f, 11.5f); lineTo(12.5f, 20f)
        arcTo(5f, 5f, 0f, false, true, 5.5f, 13f); lineTo(14.5f, 4f)
        arcTo(3.5f, 3.5f, 0f, false, true, 19.5f, 9f); lineTo(10.5f, 18f)
        arcTo(2f, 2f, 0f, false, true, 7.5f, 15f); lineTo(15.5f, 7f)
    }
    val Documento = icono("documento") {
        moveTo(14f, 3f); lineTo(7f, 3f)
        arcTo(2f, 2f, 0f, false, false, 5f, 5f); lineTo(5f, 19f)
        arcTo(2f, 2f, 0f, false, false, 7f, 21f); lineTo(17f, 21f)
        arcTo(2f, 2f, 0f, false, false, 19f, 19f); lineTo(19f, 8f); close()
        moveTo(14f, 3f); lineTo(14f, 8f); lineTo(19f, 8f)
    }
    val Guardar = icono("guardar") {
        moveTo(12f, 4f); lineTo(12f, 15f)
        moveTo(7f, 10f); lineTo(12f, 15f); lineTo(17f, 10f)
        moveTo(5f, 20f); lineTo(19f, 20f)
    }
    val Abajo = icono("abajo") {
        moveTo(12f, 5f); lineTo(12f, 19f)
        moveTo(6f, 13f); lineTo(12f, 19f); lineTo(18f, 13f)
    }
    val Check = icono("check") {
        moveTo(5f, 12.5f); lineTo(9.5f, 17f); lineTo(19f, 7f)
    }
    val DobleCheck = icono("doble_check") {
        moveTo(2f, 12.5f); lineTo(6.5f, 17f); lineTo(16f, 7f)
        moveTo(11.5f, 15.5f); lineTo(13f, 17f); lineTo(22.5f, 7f)
    }
    val Editar = icono("editar") {
        moveTo(4f, 20f); lineTo(8f, 19f); lineTo(19f, 8f)
        lineTo(16f, 5f); lineTo(5f, 16f); close()
        moveTo(14f, 7f); lineTo(17f, 10f)
    }
    val Eliminar = icono("eliminar") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(9f, 7f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f)
        moveTo(6f, 7f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 7f)
        moveTo(10f, 11f); lineTo(10f, 16f)
        moveTo(14f, 11f); lineTo(14f, 16f)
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
