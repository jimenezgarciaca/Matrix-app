package io.github.jimenezgarciaca.charla.datos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.media
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.room.message.image
import de.connect2x.trixnity.clientserverapi.model.media.ThumbnailResizingMethod
import de.connect2x.trixnity.core.model.RoomId
import de.connect2x.trixnity.core.model.events.m.room.RoomMessageEventContent
import de.connect2x.trixnity.core.model.events.m.room.ThumbnailInfo
import de.connect2x.trixnity.utils.toByteArrayFlow
import io.github.jimenezgarciaca.charla.logica.ajustar
import io.ktor.http.ContentType
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Descarga, decodifica y envía imágenes. Las imágenes cifradas se guardan
 * cifradas en la caché de Trixnity; aquí solo se guardan en memoria ya decodificadas.
 */
object Imagenes {
    private const val TAG = "Charla"
    private const val MAX_DESCARGA = 50L * 1024 * 1024
    // Lado mayor al decodificar: la burbuja mide como mucho 260 dp (unos 680 px en el Pixel 8) y el visor
    // amplía hasta 6 veces. Tamaño exacto, no potencias de 2: una foto de 48 Mpx ya no ocupa 190 MB en memoria.
    private const val LADO_MINIATURA = 720
    private const val LADO_COMPLETA = 3072
    private const val LADO_ENVIO = 2560
    private const val LADO_MINIATURA_ENVIO = 800

    // Envíos en un ámbito de la app: no se cortan al cambiar de pantalla.
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _enviando = MutableStateFlow(0)
    /** Imágenes que se están preparando para enviar. */
    val enviando: StateFlow<Int> = _enviando.asStateFlow()

    private val cache = object : LruCache<String, ImageBitmap>(64 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
    }

    /** Al cerrar sesión no quedan imágenes de la cuenta en memoria. */
    fun vaciar() = cache.evictAll()

    suspend fun miniatura(cliente: MatrixClient, clave: String, c: RoomMessageEventContent.FileBased.Image): ImageBitmap? {
        val k = "m:$clave"
        cache.get(k)?.let { return it }
        return withContext(Dispatchers.IO) {
            val bytes = descargarMiniatura(cliente, c) ?: return@withContext null
            decodificar(bytes, LADO_MINIATURA)
        }?.also { cache.put(k, it) }
    }

    suspend fun completa(cliente: MatrixClient, clave: String, c: RoomMessageEventContent.FileBased.Image): ImageBitmap? {
        val k = "c:$clave"
        cache.get(k)?.let { return it }
        return withContext(Dispatchers.IO) {
            // El original no se guarda en disco: solo se descarga al abrir el visor.
            val bytes = descargarOriginal(cliente, c, guardar = false) ?: return@withContext null
            decodificar(bytes, LADO_COMPLETA)
        }?.also { cache.put(k, it) }
    }

    private suspend fun descargarMiniatura(cliente: MatrixClient, c: RoomMessageEventContent.FileBased.Image): ByteArray? {
        val info = c.info
        info?.thumbnailFile?.let { f ->
            cliente.media.getEncryptedMedia(f, MAX_DESCARGA).getOrNull()?.toByteArray(maxSize = MAX_DESCARGA)?.let { return it }
        }
        info?.thumbnailUrl?.let { u ->
            cliente.media.getMedia(u, MAX_DESCARGA).getOrNull()?.toByteArray(maxSize = MAX_DESCARGA)?.let { return it }
        }
        c.url?.let { u ->
            cliente.media.getThumbnail(u, 800, 800, MAX_DESCARGA, method = ThumbnailResizingMethod.SCALE)
                .getOrNull()?.toByteArray(maxSize = MAX_DESCARGA)?.let { return it }
        }
        return descargarOriginal(cliente, c)
    }

    private suspend fun descargarOriginal(
        cliente: MatrixClient,
        c: RoomMessageEventContent.FileBased.Image,
        guardar: Boolean = true,
    ): ByteArray? {
        val medio = when {
            c.file != null -> cliente.media.getEncryptedMedia(c.file!!, MAX_DESCARGA, expectedSize = c.info?.size, saveToCache = guardar)
            c.url != null -> cliente.media.getMedia(c.url!!, MAX_DESCARGA, expectedSize = c.info?.size, saveToCache = guardar)
            else -> return null
        }
        return medio.onFailure { Log.w(TAG, "No se pudo descargar una imagen: ${it.javaClass.simpleName}") }
            .getOrNull()?.toByteArray(maxSize = MAX_DESCARGA)
    }

    /** ImageDecoder aplica la orientación EXIF; se reduce al tamaño exacto con el lado mayor limitado. */
    private fun decodificar(bytes: ByteArray, maximo: Int): ImageBitmap? = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { d, info, _ ->
            val (w, h) = ajustar(info.size.width, info.size.height, maximo)
            d.setTargetSize(w, h)
        }.asImageBitmap()
    }.onFailure { Log.w(TAG, "No se pudo decodificar una imagen: ${it.javaClass.simpleName}") }.getOrNull()

    /**
     * Prepara y envía una imagen elegida en el selector del sistema. Se vuelve a
     * codificar en JPEG: se quitan los metadatos (ubicación incluida) y se limita
     * el lado mayor a 2560 px. Devuelve el error por [alFallar].
     */
    fun enviar(context: Context, cliente: MatrixClient, sala: RoomId, uri: Uri, alFallar: (String) -> Unit) {
        ambito.launch { enviarUna(context, cliente, sala, uri, alFallar) }
    }

    /** Igual que [enviar], y vuelve cuando la imagen está en la cola de envío: para mandar varias en orden. */
    suspend fun enviarUna(context: Context, cliente: MatrixClient, sala: RoomId, uri: Uri, alFallar: (String) -> Unit) {
        val app = context.applicationContext
        _enviando.update { it + 1 }
        withContext(Dispatchers.Default) {
            try {
                val p = preparar(app, uri)
                cliente.room.sendMessage(sala) {
                    image(
                        body = "imagen.jpg",
                        image = p.imagen.toByteArrayFlow(),
                        fileName = "imagen.jpg",
                        type = ContentType.Image.JPEG,
                        size = p.imagen.size.toLong(),
                        height = p.alto,
                        width = p.ancho,
                        thumbnail = p.miniatura.toByteArrayFlow(),
                        thumbnailInfo = ThumbnailInfo(
                            width = p.anchoMiniatura,
                            height = p.altoMiniatura,
                            mimeType = "image/jpeg",
                            size = p.miniatura.size.toLong(),
                        ),
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo enviar una imagen: ${e.javaClass.simpleName}")
                alFallar("No se ha podido enviar la imagen")
            } finally {
                _enviando.update { it - 1 }
            }
        }
    }

    private class Preparada(
        val imagen: ByteArray,
        val ancho: Int,
        val alto: Int,
        val miniatura: ByteArray,
        val anchoMiniatura: Int,
        val altoMiniatura: Int,
    )

    private fun preparar(context: Context, uri: Uri): Preparada {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
            val (w, h) = ajustar(info.size.width, info.size.height, LADO_ENVIO)
            d.setTargetSize(w, h)
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val imagen = jpeg(bitmap, 85)
        val (tw, th) = ajustar(bitmap.width, bitmap.height, LADO_MINIATURA_ENVIO)
        val mini = Bitmap.createScaledBitmap(bitmap, tw, th, true)
        val miniatura = jpeg(mini, 80)
        return Preparada(imagen, bitmap.width, bitmap.height, miniatura, tw, th)
    }

    private fun jpeg(bitmap: Bitmap, calidad: Int): ByteArray =
        ByteArrayOutputStream().use { s -> bitmap.compress(Bitmap.CompressFormat.JPEG, calidad, s); s.toByteArray() }
}
