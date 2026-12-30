package io.github.jimenezgarciaca.charla

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.jimenezgarciaca.charla.datos.Avisos
import io.github.jimenezgarciaca.charla.datos.Bloqueo
import io.github.jimenezgarciaca.charla.datos.Compartir
import io.github.jimenezgarciaca.charla.logica.esIdSala
import io.github.jimenezgarciaca.charla.ui.App
import io.github.jimenezgarciaca.charla.ui.ConBloqueo
import io.github.jimenezgarciaca.charla.ui.TemaCharla

class MainActivity : ComponentActivity() {
    private val sesion get() = (application as CharlaApp).sesion

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Sin miniatura en la vista de apps recientes; las capturas de pantalla siguen permitidas.
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        if (savedInstanceState == null) atender(intent)
        setContent { TemaCharla { ConBloqueo(this) { App(sesion) } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        atender(intent)
    }

    private fun atender(intent: Intent?) {
        if (intent != null && Compartir.esCompartir(intent)) sesion.recibir(intent) else abrirSalaDe(intent)
    }

    /** Al tocar una notificación se abre su sala. El dato se valida: la actividad es exportada. */
    private fun abrirSalaDe(intent: Intent?) {
        val sala = intent?.getStringExtra(Avisos.EXTRA_SALA)
        if (esIdSala(sala)) sesion.salaPendiente.value = sala
    }

    // Con la app visible, sincronización continua; fuera de pantalla, el servicio o el trabajo periódico.
    override fun onStart() {
        super.onStart()
        Bloqueo.alEntrar(this)
        sesion.entrarEnPantalla()
    }

    override fun onStop() {
        super.onStop()
        Bloqueo.alSalir()
        sesion.salirDePantalla()
    }
}
