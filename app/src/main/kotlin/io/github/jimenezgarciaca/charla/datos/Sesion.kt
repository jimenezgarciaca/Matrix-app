package io.github.jimenezgarciaca.charla.datos

import android.content.Context
import android.util.Log
import androidx.room3.Room
import de.connect2x.sqlitenity.encrypted.driver.EncryptedSQLiteDriver
import de.connect2x.sqlitenity.encrypted.driver.EncryptionKey
import de.connect2x.trixnity.client.CryptoDriverModule
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.MediaStoreModule
import de.connect2x.trixnity.client.RepositoriesModule
import de.connect2x.trixnity.client.create
import de.connect2x.trixnity.client.cryptodriver.vodozemac.vodozemac
import de.connect2x.trixnity.client.media.okio.okio
import de.connect2x.trixnity.client.serverDiscovery
import de.connect2x.trixnity.client.store.repository.room.TrixnityRoomDatabase
import de.connect2x.trixnity.client.store.repository.room.room
import de.connect2x.trixnity.clientserverapi.client.MatrixClientAuthProviderData
import de.connect2x.trixnity.clientserverapi.client.classicLoginWithPassword
import de.connect2x.trixnity.clientserverapi.model.authentication.IdentifierType
import io.github.jimenezgarciaca.charla.logica.Servidor
import io.github.jimenezgarciaca.charla.logica.normalizarServidor
import io.github.jimenezgarciaca.charla.logica.servidorDeUsuario
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.Url
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath

sealed interface EstadoSesion {
    data object Cargando : EstadoSesion
    data object SinSesion : EstadoSesion
    data class Activa(val cliente: MatrixClient) : EstadoSesion
    data class Fallo(val mensaje: String) : EstadoSesion
}

/**
 * Una sola cuenta. El cliente de Trixnity guarda la sesión en una base de datos
 * cifrada; aquí solo se recuerda si hay sesión iniciada.
 */
class Sesion(private val app: Context) {
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val cerrojo = Mutex()
    private val motor by lazy { OkHttp.create() }
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _estado = MutableStateFlow<EstadoSesion>(EstadoSesion.Cargando)
    val estado: StateFlow<EstadoSesion> = _estado.asStateFlow()

    /** La app está en pantalla: sincronización continua. Si no, la hace el trabajo periódico. */
    @Volatile
    var visible = false
        private set

    /** Sala que abrir al tocar una notificación. */
    val salaPendiente = MutableStateFlow<String?>(null)

    fun abrir() {
        ambito.launch {
            cerrojo.withLock {
                if (_estado.value is EstadoSesion.Activa) return@withLock
                if (!prefs.getBoolean(INICIADA, false)) {
                    _estado.value = EstadoSesion.SinSesion
                    return@withLock
                }
                _estado.value = runCatching { crearCliente(null) }
                    .fold(
                        onSuccess = {
                            Avisos.programar(app)
                            Indice.escuchar(app, it)
                            EstadoSesion.Activa(it)
                        },
                        onFailure = {
                            Log.e(TAG, "No se pudo abrir la sesión guardada: ${it.javaClass.simpleName}")
                            EstadoSesion.Fallo("No se ha podido abrir la sesión guardada.")
                        },
                    )
            }
        }
    }

    /** Devuelve null si entra, o el motivo del fallo. */
    suspend fun entrar(servidor: String, usuario: String, clave: String): String? = cerrojo.withLock {
        val entrada = servidor.ifBlank { servidorDeUsuario(usuario) ?: "" }
        val url = when (val s = normalizarServidor(entrada)) {
            is Servidor.Invalido -> return@withLock s.motivo
            is Servidor.Valido -> s.url
        }
        if (usuario.isBlank() || clave.isEmpty()) return@withLock "Escribe el usuario y la contraseña"
        val base = url.serverDiscovery(httpClientEngine = motor).getOrElse { Url(url) }
        if (base.protocol.name != "https") return@withLock "El servidor anuncia una dirección sin https"

        val auth = MatrixClientAuthProviderData.classicLoginWithPassword(
            baseUrl = base,
            identifier = IdentifierType.User(usuario.trim()),
            password = clave,
            initialDeviceDisplayName = "Charla (Android)",
            httpClientEngine = motor,
        ).getOrElse { return@withLock motivo(it) }

        borrarDatosLocales()
        runCatching { crearCliente(auth) }
            .fold(
                onSuccess = {
                    prefs.edit().putBoolean(INICIADA, true).commit()
                    Avisos.programar(app)
                    Indice.escuchar(app, it)
                    _estado.value = EstadoSesion.Activa(it)
                    null
                },
                onFailure = {
                    Log.e(TAG, "No se pudo crear el cliente: ${it.javaClass.simpleName}")
                    borrarDatosLocales()
                    "No se ha podido preparar la sesión en el móvil"
                },
            )
    }

    /** Cierra la sesión en el servidor (si se puede) y borra todo lo guardado en el móvil. */
    suspend fun salir() = cerrojo.withLock {
        val cliente = (_estado.value as? EstadoSesion.Activa)?.cliente
        if (cliente != null) {
            runCatching { cliente.logout() }
            runCatching { cliente.closeSuspending() }
        }
        Avisos.retirarTodo(app)
        Conversaciones.vaciar()
        Indice.borrar(app)
        Imagenes.vaciar()
        Archivos.borrarCopias(app)
        borrarDatosLocales()
        prefs.edit().clear().commit()
        _estado.value = EstadoSesion.SinSesion
    }

    fun empezarSincronizacion() {
        visible = true
        val cliente = (_estado.value as? EstadoSesion.Activa)?.cliente ?: return
        ambito.launch { cliente.startSync() }
    }

    fun pararSincronizacion() {
        visible = false
        val cliente = (_estado.value as? EstadoSesion.Activa)?.cliente ?: return
        ambito.launch { cliente.stopSync() }
    }

    private suspend fun crearCliente(auth: MatrixClientAuthProviderData?): MatrixClient = withContext(Dispatchers.IO) {
        val clave = ClaveBaseDatos.obtener(app)
        val baseDatos = Room.databaseBuilder<TrixnityRoomDatabase>(app, BD)
            .setDriver(EncryptedSQLiteDriver(EncryptionKey(clave)))
        val medios = File(app.filesDir, MEDIOS).apply { mkdirs() }
        Archivos.podarMedios(medios)
        val cliente = MatrixClient.create(
            repositoriesModule = RepositoriesModule.room(baseDatos),
            mediaStoreModule = MediaStoreModule.okio(medios.toOkioPath()),
            cryptoDriverModule = CryptoDriverModule.vodozemac(),
            authProviderData = auth,
        ) {
            name = "charla"
            httpClientEngine = motor
        }.getOrThrow()
        // Sin pantalla (arranque por el trabajo periódico) no se deja una sincronización continua.
        if (visible) cliente.startSync()
        cliente
    }

    private fun borrarDatosLocales() {
        app.deleteDatabase(BD)
        File(app.filesDir, MEDIOS).deleteRecursively()
        ClaveBaseDatos.borrar(app)
    }

    private fun motivo(error: Throwable): String {
        val cadena = generateSequence(error) { it.cause }.toList()
        return when {
            cadena.any { it is IOException } -> "No se puede conectar con el servidor"
            cadena.any { it.toString().contains("M_FORBIDDEN") } -> "Usuario o contraseña incorrectos"
            cadena.any { it.toString().contains("M_LIMIT_EXCEEDED") } -> "Demasiados intentos. Espera un poco"
            else -> "No se ha podido iniciar sesión"
        }
    }

    private companion object {
        const val TAG = "Charla"
        const val PREFS = "charla_sesion"
        const val INICIADA = "iniciada"
        const val BD = "trixnity.db"
        const val MEDIOS = "medios"
    }
}
