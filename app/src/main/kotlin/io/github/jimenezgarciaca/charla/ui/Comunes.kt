package io.github.jimenezgarciaca.charla.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jimenezgarciaca.charla.logica.inicial

/** Avatar con la inicial del nombre. El tono depende del nombre para distinguir salas. */
@Composable
fun Avatar(nombre: String, tamano: Dp = 48.dp) {
    val c = MaterialTheme.colorScheme
    val (fondo, texto) = when ((nombre.hashCode() and 0x7fffffff) % 3) {
        0 -> c.primaryContainer to c.onPrimaryContainer
        1 -> c.secondaryContainer to c.onSecondaryContainer
        else -> c.tertiaryContainer to c.onTertiaryContainer
    }
    Box(
        Modifier.size(tamano).background(fondo, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(inicial(nombre), color = texto, fontSize = (tamano.value * 0.38f).sp, style = MaterialTheme.typography.titleMedium)
    }
}
