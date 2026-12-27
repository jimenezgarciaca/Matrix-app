package io.github.jimenezgarciaca.charla

import android.app.Application
import de.connect2x.lognity.api.backend.Backend
import de.connect2x.lognity.api.logger.Level
import io.github.jimenezgarciaca.charla.datos.Archivos
import io.github.jimenezgarciaca.charla.datos.Avisos
import io.github.jimenezgarciaca.charla.datos.Red
import io.github.jimenezgarciaca.charla.datos.Sesion

class CharlaApp : Application() {
    lateinit var sesion: Sesion
        private set

    override fun onCreate() {
        super.onCreate()
        // Registro de Trixnity: en release solo avisos y errores.
        Backend.configSpec = { level = if (BuildConfig.DEBUG) Level.INFO else Level.WARN }
        Avisos.crearCanal(this)
        Red.iniciar(this)
        Archivos.limpiarCopias(this)
        sesion = Sesion(this)
        sesion.abrir()
    }
}
