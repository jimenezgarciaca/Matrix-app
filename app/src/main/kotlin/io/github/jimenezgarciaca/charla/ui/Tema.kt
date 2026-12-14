package io.github.jimenezgarciaca.charla.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** Material You: colores tomados del fondo de pantalla. */
@Composable
fun TemaCharla(contenido: @Composable () -> Unit) {
    val context = LocalContext.current
    val colores = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    MaterialTheme(colorScheme = colores, content = contenido)
}
