package io.github.jimenezgarciaca.charla.datos

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.media
import de.connect2x.trixnity.client.media.PlatformMedia
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.room.message.file
import de.connect2x.trixnity.clientserverapi.model.media.FileTransferProgress
import de.connect2x.trixnity.core.model.events.m.room.RoomMessageEventContent
import de.connect2x.trixnity.core.model.RoomId
import io.github.jimenezgarciaca.charla.logica.FicheroCache
import io.github.jimenezgarciaca.charla.logica.MAX_ARCHIVO
import io.github.jimenezgarciaca.charla.logica.extensionDe
import io.github.jimenezgarciaca.charla.logica.limiteSubida
import io.github.jimenezgarciaca.charla.logica.nombreSeguro
import io.github.jimenezgarciaca.charla.logica.seleccionarParaBorrar
import io.github.jimenezgarciaca.charla.logica.tamanoLegible
import io.ktor.http.ContentType
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Envío y apertura de archivos (PDF, documentos, vídeos, audios…). Los envíos y las descargas van en un ámbito de
 * la app: no se cortan al salir de la conversación.
 */
object Archivos {
    private const val TAG = "Charla"
    private const val CARPETA = "archivos"
    private const val UN_DIA = 24L * 60 * 60 * 1000
    private const val MEDIOS_EDAD = 30 * UN_DIA
    private const val MEDIOS_TOTAL = 500L * 1024 * 1024
    private const val BLOQUE = 64 * 1024

    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Descargas en curso: clave del mensaje → fracción descargada (null si no se conoce el total). */
    private val _descargas = MutableStateFlow<Map<String, Float?>>(emptyMap())
    val descargas: StateFlow<Map<String, Float?>> = _descargas.asStateFlow()

    @Volatile private var limiteServidor: Long? = null

    private suspend fun limite(cliente: MatrixClient): Long {
        val conocido = limiteServidor
        if (conocido != null) return limiteSubida(conocido)
        val delServidor = cliente.api.media.getConfig().getOrNull()?.maxUploadSize
        if (delServidor != null) limiteServidor = delServidor
        return limiteSubida(delServidor)
    }

    /** Envía el archivo elegido en el selector del sistema, tal cual y sin cargarlo entero en memoria. */
    fun enviar(context: Context, cliente: MatrixClient, sala: RoomId, uri: Uri, avisar: (String) -> Unit) {
        ambito.launch { enviarUno(context, cliente, sala, uri, avisar) }
    }

    /** Fotos y archivos compartidos desde otra app, de uno en uno y en su orden. */
    fun enviarVarios(context: Context, cliente: MatrixClient, sala: RoomId, adjuntos: List<Adjunto>, avisar: (String) -> Unit) {
        ambito.launch {
            for (a in adjuntos) {
                if (a.foto) Imagenes.enviarUna(context, cliente, sala, a.uri, avisar)
                else enviarUno(context, cliente, sala, a.uri, avisar)
            }
        }
    }

    private suspend fun enviarUno(context: Context, cliente: MatrixClient, sala: RoomId, uri: Uri, avisar: (String) -> Unit) {
        val app = context.applicationContext
        try {
            val resolver = app.contentResolver
            var nombre: String? = null
            var tamano: Long? = null
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    nombre = c.getString(0)
                    tamano = if (c.isNull(1)) null else c.getLong(1)
                }
            }
            val maximo = limite(cliente)
            if ((tamano ?: 0) > maximo) {
                avisar("El archivo pasa de ${tamanoLegible(maximo)}")
                return
            }
            val nombreFinal = nombreSeguro(nombre)
            val tipo = resolver.getType(uri) ?: tipoPorExtension(nombreFinal)
            val contenido = flow {
                val entrada = resolver.openInputStream(uri) ?: throw IOException("sin contenido")
                entrada.use { s ->
                    val buf = ByteArray(BLOQUE)
                    var total = 0L
                    while (true) {
                        val n = s.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > maximo) throw IOException("demasiado grande")
                        emit(buf.copyOf(n))
                    }
                }
            }.flowOn(Dispatchers.IO)
            cliente.room.sendMessage(sala) {
                file(
                    body = nombreFinal,
                    file = contenido,
                    fileName = nombreFinal,
                    type = runCatching { ContentType.parse(tipo) }.getOrDefault(ContentType.Application.OctetStream),
                    size = tamano,
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo enviar un archivo: ${e.javaClass.simpleName}")
            avisar("No se ha podido enviar el archivo")
        }
    }

    /** Descarga (y descifra) el archivo y lo abre con la app que elija Android. */
    fun abrir(context: Context, cliente: MatrixClient, clave: String, c: RoomMessageEventContent.FileBased, avisar: (String) -> Unit) {
        val app = context.applicationContext
        if (_descargas.value.containsKey(clave)) return
        ambito.launch {
            try {
                val destino = copiaLocal(app, cliente, clave, c) ?: run {
                    avisar("No se ha podido descargar el archivo")
                    return@launch
                }
                val uri = FileProvider.getUriForFile(app, "${app.packageName}.archivos", destino)
                val intent = Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, tipoDe(c, destino.name))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                withContext(Dispatchers.Main) {
                    try {
                        app.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        avisar("No hay ninguna app para abrir este archivo")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo abrir un archivo: ${e.javaClass.simpleName}")
                avisar("No se ha podido abrir el archivo")
            }
        }
    }

    /** Descarga el archivo en el destino elegido por el usuario (por ejemplo, Descargas). */
    fun guardar(context: Context, cliente: MatrixClient, clave: String, c: RoomMessageEventContent.FileBased, destino: Uri, avisar: (String) -> Unit) {
        val app = context.applicationContext
        ambito.launch {
            try {
                val local = copiaLocal(app, cliente, clave, c) ?: run {
                    avisar("No se ha podido descargar el archivo")
                    return@launch
                }
                val salida = app.contentResolver.openOutputStream(destino) ?: throw IOException("sin destino")
                salida.use { o -> local.inputStream().use { it.copyTo(o) } }
                avisar("Archivo guardado")
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo guardar un archivo: ${e.javaClass.simpleName}")
                avisar("No se ha podido guardar el archivo")
            }
        }
    }

    /** Nombre seguro con el que se ofrece el archivo al guardarlo. */
    fun nombreDe(c: RoomMessageEventContent.FileBased): String = nombreSeguro(c.fileName ?: c.body)

    fun tipoDe(c: RoomMessageEventContent.FileBased, nombre: String = nombreDe(c)): String =
        c.info?.mimeType?.takeIf { it.contains('/') } ?: tipoPorExtension(nombre)

    private fun tipoPorExtension(nombre: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(extensionDe(nombre).lowercase()) ?: "application/octet-stream"

    /** Copia descifrada en la caché de la app; se reutiliza si ya existe. */
    private suspend fun copiaLocal(app: Context, cliente: MatrixClient, clave: String, c: RoomMessageEventContent.FileBased): File? {
        val base = File(app.cacheDir, CARPETA)
        val carpeta = File(base, resumen(clave)).apply { mkdirs() }
        val destino = File(carpeta, nombreDe(c))
        // El nombre viene de otro usuario: el fichero tiene que quedar dentro de su carpeta.
        if (destino.canonicalFile.parentFile != carpeta.canonicalFile) return null
        if (destino.exists() && destino.length() > 0) return destino
        _descargas.update { it + (clave to null) }
        try {
            val total = c.info?.size
            val alProgresar: (FileTransferProgress) -> Unit = { p ->
                val t = p.total ?: total
                if (t != null && t > 0) _descargas.update { it + (clave to (p.transferred.toFloat() / t).coerceIn(0f, 1f)) }
            }
            val medio: PlatformMedia = when {
                c.file != null -> cliente.media.getEncryptedMedia(c.file!!, MAX_ARCHIVO, expectedSize = total, onProgress = alProgresar, saveToCache = false)
                c.url != null -> cliente.media.getMedia(c.url!!, MAX_ARCHIVO, expectedSize = total, onProgress = alProgresar, saveToCache = false)
                else -> return null
            }.getOrNull() ?: return null
            val parcial = File(carpeta, ".descarga")
            FileOutputStream(parcial).use { o -> medio.collect { o.write(it) } }
            if (!parcial.renameTo(destino)) {
                parcial.delete()
                return null
            }
            return destino
        } finally {
            _descargas.update { it - clave }
        }
    }

    private fun resumen(texto: String): String =
        MessageDigest.getInstance("SHA-256").digest(texto.toByteArray()).take(12).joinToString("") { "%02x".format(it) }

    /** Copias abiertas hace más de un día; se llama al arrancar. */
    fun limpiarCopias(context: Context) {
        val base = File(context.applicationContext.cacheDir, CARPETA)
        ambito.launch {
            val ahora = System.currentTimeMillis()
            base.listFiles()?.forEach { if (ahora - it.lastModified() > UN_DIA) it.deleteRecursively() }
        }
    }

    /** Al cerrar sesión no quedan copias de archivos, tampoco de lo que se esté descargando. */
    suspend fun borrarCopias(context: Context) {
        ambito.coroutineContext.job.children.toList().forEach { it.cancelAndJoin() }
        limiteServidor = null
        File(context.applicationContext.cacheDir, CARPETA).deleteRecursively()
    }

    /**
     * Caché de medios de Trixnity: borra lo que lleva 30 días sin tocar y, por encima de 500 MB, lo más antiguo.
     * Solo ficheros del primer nivel (las subcarpetas de Trixnity no se tocan). Se llama antes de crear el cliente.
     */
    fun podarMedios(carpeta: File) {
        val ficheros = carpeta.listFiles()?.filter { it.isFile }.orEmpty()
        val datos = ficheros.map { FicheroCache(it.name, it.lastModified(), it.length()) }
        val borrar = seleccionarParaBorrar(datos, System.currentTimeMillis(), MEDIOS_EDAD, MEDIOS_TOTAL).map { it.nombre }.toSet()
        ficheros.filter { it.name in borrar }.forEach { it.delete() }
    }
}
