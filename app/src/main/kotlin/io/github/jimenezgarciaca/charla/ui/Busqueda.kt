package io.github.jimenezgarciaca.charla.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.store.RoomUser
import de.connect2x.trixnity.core.model.EventId
import de.connect2x.trixnity.core.model.RoomId
import de.connect2x.trixnity.core.model.UserId
import de.connect2x.trixnity.core.model.events.m.room.RoomMessageEventContent
import io.github.jimenezgarciaca.charla.datos.Descarga
import io.github.jimenezgarciaca.charla.datos.Indice
import io.github.jimenezgarciaca.charla.datos.Resultado
import io.github.jimenezgarciaca.charla.logica.FORMATO_HTML
import io.github.jimenezgarciaca.charla.logica.direcciones
import io.github.jimenezgarciaca.charla.logica.enlaceAbrible
import io.github.jimenezgarciaca.charla.logica.enlaceEnganoso
import io.github.jimenezgarciaca.charla.logica.etiquetaFecha
import io.github.jimenezgarciaca.charla.logica.fragmento
import io.github.jimenezgarciaca.charla.logica.palabrasConsulta
import io.github.jimenezgarciaca.charla.logica.parteLocal
import io.github.jimenezgarciaca.charla.logica.prepararHtmlRecibido
import io.github.jimenezgarciaca.charla.logica.usuarioDeEnlace
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val FECHA_LARGA = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-ES"))

private fun fechaLarga(milis: Long): String = FECHA_LARGA.format(Instant.ofEpochMilli(milis).atZone(ZoneId.systemDefault()))

/** Colores para el texto de un mensaje: enlaces, menciones a otros y mención propia. */
data class ColoresTexto(val enlace: Color, val mencion: Color, val fondoMencion: Color, val propia: Color, val fondoPropia: Color)

/**
 * Texto de un mensaje para mostrarlo: el HTML de otros clientes (negrita, cursiva, enlaces, listas, menciones) o el
 * texto plano con las direcciones enlazadas. Solo se abren enlaces `https` y `mailto`; las menciones no se abren.
 */
fun textoMensaje(c: RoomMessageEventContent, plano: String, miUsuario: String, colores: ColoresTexto, abrir: (url: String, enganoso: Boolean) -> Unit): AnnotatedString {
    val estiloEnlace = TextLinkStyles(SpanStyle(color = colores.enlace, textDecoration = TextDecoration.Underline))
    // Direcciones cuyo texto a la vista es el de otro sitio: se avisa antes de abrirlas.
    val enganosas = mutableSetOf<String>()
    val alTocar = LinkInteractionListener { l ->
        (l as? LinkAnnotation.Url)?.url?.let { if (enlaceAbrible(it)) abrir(it, it in enganosas) }
    }
    val html = if (c.format == FORMATO_HTML) c.formattedBody?.let { prepararHtmlRecibido(it) } else null
    val base = if (html != null) {
        runCatching { AnnotatedString.fromHtml(html, linkStyles = estiloEnlace, linkInteractionListener = alTocar) }.getOrNull()
    } else null
    if (base == null) {
        return buildAnnotatedString {
            append(plano)
            for ((rango, url) in direcciones(plano)) {
                addLink(LinkAnnotation.Url(url, estiloEnlace, alTocar), rango.first, rango.last + 1)
            }
        }
    }
    val recortado = base.subSequence(0, base.text.trimEnd().length)
    return buildAnnotatedString {
        append(recortado)
        for (r in recortado.getLinkAnnotations(0, recortado.length)) {
            val url = (r.item as? LinkAnnotation.Url)?.url ?: continue
            if (enlaceEnganoso(recortado.text.substring(r.start, r.end), url)) enganosas += url
            val usuario = usuarioDeEnlace(url) ?: continue
            val propia = usuario == miUsuario
            addStyle(
                SpanStyle(
                    color = if (propia) colores.propia else colores.mencion,
                    background = if (propia) colores.fondoPropia else colores.fondoMencion,
                    fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.None,
                ),
                r.start,
                r.end,
            )
        }
    }
}

/** Campo de búsqueda que sustituye a la cabecera. */
@Composable
fun CabeceraBusqueda(consulta: String, onCambio: (String) -> Unit, onCerrar: () -> Unit, modifier: Modifier = Modifier) {
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { foco.requestFocus() }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onCerrar) { Icon(Iconos.Volver, contentDescription = "Cerrar búsqueda") }
        TextField(
            value = consulta,
            onValueChange = onCambio,
            placeholder = { Text("Buscar en la conversación") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f).padding(end = 8.dp).focusRequester(foco),
        )
    }
}

/** Resultados de la búsqueda en una sala, con lo que abarca el índice y la descarga del historial. */
@Composable
fun PanelBusqueda(cliente: MatrixClient, idSala: RoomId, consulta: String, onElegir: (EventId) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val version by Indice.version.collectAsState()
    val descargas by Indice.descargas.collectAsState()
    var resultados by remember { mutableStateOf<List<Resultado>>(emptyList()) }
    var cobertura by remember { mutableStateOf<Pair<Long?, Boolean>>(null to false) }
    LaunchedEffect(consulta, version) {
        delay(250)
        resultados = Indice.buscar(context, consulta, idSala)
    }
    LaunchedEffect(idSala, version) { cobertura = Indice.cobertura(context, idSala) }
    val palabras = palabrasConsulta(consulta)
    val colores = MaterialTheme.colorScheme

    LazyColumn(modifier, contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Text(
                when {
                    palabras.all { it.length < 2 } -> "Escribe al menos dos letras"
                    resultados.isEmpty() -> "Sin resultados en esta sala"
                    resultados.size == 1 -> "1 resultado en esta sala"
                    else -> "${resultados.size} resultados en esta sala"
                },
                style = MaterialTheme.typography.labelLarge,
                color = colores.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
        items(resultados, key = { it.evento.full }) { r ->
            FilaResultado(cliente, r, palabras, sala = null) { onElegir(r.evento) }
        }
        item {
            CajaCobertura(cobertura.first, cobertura.second, descargas[idSala],
                onDescargar = { Indice.descargarHistorial(context, cliente, idSala) },
                onCancelar = { Indice.cancelarDescarga(idSala) },
            )
        }
    }
}

/** Un mensaje encontrado: autor (y sala, en la búsqueda general), fecha y fragmento con la coincidencia marcada. */
@Composable
fun FilaResultado(cliente: MatrixClient, r: Resultado, palabras: List<String>, sala: String?, onClick: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    val propio = r.autor == cliente.userId.full
    val autor = if (propio) "Tú" else remember(r.sala, r.autor) { nombreUsuario(cliente, r.sala, UserId(r.autor)) }
        .collectAsState(parteLocal(r.autor)).value
    val (texto, rango) = fragmento(r.texto, palabras)
    val marcado = buildAnnotatedString {
        append(texto)
        if (rango != null) addStyle(SpanStyle(background = colores.tertiaryContainer, color = colores.onTertiaryContainer), rango.first, rango.last + 1)
    }
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (sala != null) "$sala · $autor" else autor,
                style = MaterialTheme.typography.labelLarge,
                color = colores.tertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                etiquetaFecha(Instant.ofEpochMilli(r.fecha), Instant.now(), ZoneId.systemDefault()),
                style = MaterialTheme.typography.labelMedium,
                color = colores.onSurfaceVariant,
            )
        }
        Text(marcado, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    HorizontalDivider(color = colores.outlineVariant.copy(alpha = 0.4f))
}

@Composable
private fun CajaCobertura(desde: Long?, completa: Boolean, descarga: Descarga?, onDescargar: () -> Unit, onCancelar: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(16.dp).background(colores.surfaceContainer, RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            descarga?.activa == true -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        "Descargando historial… ${descarga.mensajes} mensajes" + (descarga.hasta?.let { ", hasta el ${fechaLarga(it)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = colores.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                TextButton(onClick = onCancelar) { Text("Detener") }
            }
            completa || descarga?.completa == true -> Text(
                "Historial completo guardado en el móvil" + (desde?.let { ", desde el ${fechaLarga(it)}." } ?: "."),
                style = MaterialTheme.typography.bodySmall,
                color = colores.onSurfaceVariant,
            )
            else -> {
                Text(
                    if (desde != null) "Solo se busca en lo guardado en el móvil, desde el ${fechaLarga(desde)}."
                    else "Aún no hay mensajes de esta sala guardados para buscar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colores.onSurfaceVariant,
                )
                OutlinedButton(onClick = onDescargar) { Text("Descargar historial anterior") }
            }
        }
    }
}

/** Miembros que encajan con lo escrito tras la `@`, sobre el campo de texto. */
@Composable
fun SugerenciasMencion(miembros: List<RoomUser>, onElegir: (RoomUser) -> Unit) {
    if (miembros.isEmpty()) return
    val colores = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            .background(colores.surfaceContainer, RoundedCornerShape(16.dp)).padding(4.dp),
    ) {
        for (m in miembros) {
            Row(
                Modifier.fillMaxWidth().clickable { onElegir(m) }.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Avatar(m.name, 36.dp)
                Column {
                    Text(m.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(m.userId.full, style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}
