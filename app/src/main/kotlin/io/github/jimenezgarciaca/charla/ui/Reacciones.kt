package io.github.jimenezgarciaca.charla.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jimenezgarciaca.charla.logica.REACCIONES_RAPIDAS
import io.github.jimenezgarciaca.charla.logica.Reaccion

/** Pastillas bajo la burbuja: emoji y número; la propia, resaltada. Tocar una pone o retira la propia. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilaReacciones(reacciones: List<Reaccion>, propio: Boolean, anchoMaximo: Dp, onTocar: (String) -> Unit) {
    val colores = MaterialTheme.colorScheme
    FlowRow(
        Modifier.widthIn(max = anchoMaximo).padding(top = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, if (propio) Alignment.End else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        reacciones.forEach { r ->
            val mia = r.mia != null
            Surface(
                onClick = { onTocar(r.clave) },
                shape = RoundedCornerShape(15.dp),
                color = if (mia) colores.tertiary.copy(alpha = 0.18f) else colores.surfaceContainer,
                border = BorderStroke(1.dp, if (mia) colores.tertiary else colores.outlineVariant),
                modifier = Modifier.heightIn(min = 30.dp).semantics {
                    contentDescription = "${r.clave} ${r.cuenta}" + if (mia) ", incluida la tuya" else ""
                },
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(r.clave, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp))
                    Text(
                        r.cuenta.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (mia) FontWeight.Medium else FontWeight.Normal,
                        color = colores.onSurface,
                    )
                }
            }
        }
    }
}

/** Fila de emojis fijos al principio del menú de pulsación larga; el ya puesto por uno mismo, resaltado. */
@Composable
fun FilaEmojisMenu(reacciones: List<Reaccion>, onElegir: (String) -> Unit) {
    val colores = MaterialTheme.colorScheme
    Row(Modifier.padding(horizontal = 8.dp).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
        REACCIONES_RAPIDAS.forEach { e ->
            val mia = reacciones.any { it.clave == e && it.mia != null }
            TextButton(
                onClick = { onElegir(e) },
                shape = RoundedCornerShape(22.dp),
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                    containerColor = if (mia) colores.tertiary.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent,
                ),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                modifier = Modifier.size(44.dp).semantics { contentDescription = (if (mia) "Quitar reacción " else "Reaccionar con ") + e },
            ) { Text(e, fontSize = 22.sp) }
        }
    }
    HorizontalDivider(Modifier.fillMaxWidth(), color = colores.outlineVariant)
}
