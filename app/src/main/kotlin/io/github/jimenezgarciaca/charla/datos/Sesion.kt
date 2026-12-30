package io.github.jimenezgarciaca.charla.datos

import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.os.SystemClock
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
import de.connect2x.trixnity.core.model.RoomId
import io.github.jimenezgarciaca.charla.logica.Actualizacion
import io.github.jimenezgarciaca.charla.logica.Diagnostico
import io.github.jimenezgarciaca.charla.logica.Servidor
import io.github.jimenezgarciaca.charla.logica.conexionMuerta
import io.github.jimenezgarciaca.charla.logica.normalizarServidor
import io.github.jimenezgarciaca.charla.logica.servidorDeUsuario
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.Url
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
    val pulso = Pulso(app)
    private val motor by lazy { OkHttp.create { addInterceptor(pulso) } }
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _estado = MutableStateFlow<EstadoSesion>(EstadoSesion.Cargando)
    val estado: StateFlow<EstadoSesion> = _estado.asStateFlow()

    private val _visible = MutableStateFlow(false)

    /** La app está en pantalla: sincronización continua. Si no, el servicio o el trabajo periódico. */
    val enPantalla: StateFlow<Boolean> = _visible.asStateFlow()
    val visible get() = _visible.value

    /** Conversación abierta ahora en la interfaz; sus mensajes no se avisan si la app está en pantalla. */
    @Volatile
    var salaAbierta: RoomId? = null

    // El modo se guarda aparte: cerrar sesión no lo cambia.
    private val ajustes = app.getSharedPreferences(AJUSTES, Context.MODE_PRIVATE)
    private val _actualizacion = MutableStateFlow(Actualizacion.de(ajustes.getString(ACTUALIZACION, null)))
    val actualizacion: StateFlow<Actualizacion> = _actualizacion.asStateFlow()

    /** Hay sesión iniciada y está elegido «Al momento». */
    val debeHaberServicio get() = prefs.getBoolean(INICIADA, false) && _actualizacion.value == Actualizacion.AL_MOMENTO

    @Volatile
    var servicio = false
        private set

    private val cerrojoSync = Mutex()
    private var sincronizando: MatrixClient? = null

    // Durante el cierre de sesión no se vuelve a abrir la sincronización del cliente que se está cerrando.
    @Volatile
    private var cerrando = false

    /** Sala que abrir al tocar una notificación. */
    val salaPendiente = MutableStateFlow<String?>(null)

    /** Lo que ha compartido otra app y aún no se ha enviado ni descartado. Solo en memoria. */
    val compartido = MutableStateFlow<Compartido?>(null)

    fun recibir(intent: Intent) {
        ambito.launch(Dispatchers.IO) {
            val c = Compartir.leer(app, intent)
            compartido.value = c
            if (c == null) withContext(Dispatchers.Main) {
                Toast.makeText(app, "Charla no puede enviar eso", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun abrir() {
        ambito.launch {
            val inicio = SystemClock.elapsedRealtime()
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
                            Diagnostico.anotar("Sesión abierta en ${SystemClock.elapsedRealtime() - inicio} ms")
                            EstadoSesion.Activa(it)
                        },
                        onFailure = {
                            Log.e(TAG, "No se pudo abrir la sesión guardada: ${it.javaClass.simpleName}")
                            EstadoSesion.Fallo("No se ha podido abrir la sesión guardada.")
                        },
                    )
            }
            ajustarSincronizacion()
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
                    ambito.launch { ajustarSincronizacion() }
                    if (debeHaberServicio) ServicioSincronizacion.iniciar(app)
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
        cerrando = true
        ServicioSincronizacion.parar(app)
        if (cliente != null) {
            runCatching { cliente.logout() }
            runCatching { cliente.closeSuspending() }
            cerrojoSync.withLock { sincronizando = null }
        }
        compartido.value = null
        Avisos.retirarTodo(app)
        Conversaciones.vaciar()
        Indice.borrar(app)
        Imagenes.vaciar()
        Archivos.borrarCopias(app)
        borrarDatosLocales()
        prefs.edit().clear().commit()
        _estado.value = EstadoSesion.SinSesion
        cerrando = false
    }

    fun entrarEnPantalla() {
        _visible.value = true
        pulso.retener = false
        if (debeHaberServicio && !servicio) ServicioSincronizacion.iniciar(app)
        ambito.launch {
            // Tras un reposo largo la conexión puede haber muerto sin que nadie lo note: se abre otra.
            if (servicio && conexionMuerta(pulso.ultima.value, SystemClock.elapsedRealtime())) reconectar()
            else ajustarSincronizacion()
        }
    }

    fun salirDePantalla() {
        _visible.value = false
        pulso.retener = servicio
        ambito.launch { ajustarSincronizacion() }
    }

    fun servicioActivo(activo: Boolean) {
        servicio = activo
        pulso.retener = activo && !visible
        ambito.launch { ajustarSincronizacion() }
    }

    fun elegirActualizacion(modo: Actualizacion) {
        ajustes.edit().putString(ACTUALIZACION, modo.clave).apply()
        _actualizacion.value = modo
        if (debeHaberServicio) ServicioSincronizacion.iniciar(app) else ServicioSincronizacion.parar(app)
    }

    /** Sincronización continua mientras la app esté en pantalla o el servicio activo. */
    private suspend fun ajustarSincronizacion() = cerrojoSync.withLock {
        val cliente = (_estado.value as? EstadoSesion.Activa)?.cliente
        val debe = (visible || servicio) && !cerrando
        if (cliente == null || (sincronizando === cliente) == debe) return@withLock
        if (debe) {
            pulso.reiniciar()
            cliente.startSync()
            sincronizando = cliente
        } else {
            cliente.stopSync()
            sincronizando = null
        }
    }

    private suspend fun reconectar() {
        cerrojoSync.withLock {
            val cliente = sincronizando ?: return@withLock
            Diagnostico.anotar("Conexión sin respuesta en ${(SystemClock.elapsedRealtime() - pulso.ultima.value) / 1000} s: se abre otra")
            cliente.stopSync()
            sincronizando = null
        }
        ajustarSincronizacion()
    }

    /**
     * Respaldo desde el trabajo periódico: comprueba que el servicio recibe respuestas y, si no, reconecta.
     * Devuelve si la sincronización continua funciona.
     */
    suspend fun comprobarServicio(): Boolean {
        if (!debeHaberServicio) return false
        if (!servicio && !ServicioSincronizacion.iniciar(app)) return false
        withTimeoutOrNull(10_000) { while (!servicio) delay(200) } ?: return false
        if (!conexionMuerta(pulso.ultima.value, SystemClock.elapsedRealtime())) return true
        val antes = pulso.respuestas
        reconectar()
        return withTimeoutOrNull(60_000) { while (pulso.respuestas == antes) delay(500) } != null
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
        // La sincronización la decide ajustarSincronizacion: sin pantalla ni servicio no se deja abierta.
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
        const val AJUSTES = "charla_ajustes"
        const val ACTUALIZACION = "actualizacion"
        const val BD = "trixnity.db"
        const val MEDIOS = "medios"
    }
}
