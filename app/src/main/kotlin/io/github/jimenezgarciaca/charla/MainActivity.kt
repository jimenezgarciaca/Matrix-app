package io.github.jimenezgarciaca.charla

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.jimenezgarciaca.charla.datos.Avisos
import io.github.jimenezgarciaca.charla.logica.esIdSala
import io.github.jimenezgarciaca.charla.ui.App
import io.github.jimenezgarciaca.charla.ui.TemaCharla

class MainActivity : ComponentActivity() {
    private val sesion get() = (application as CharlaApp).sesion

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) abrirSalaDe(intent)
        setContent { TemaCharla { App(sesion) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        abrirSalaDe(intent)
    }

    /** Al tocar una notificación se abre su sala. El dato se valida: la actividad es exportada. */
    private fun abrirSalaDe(intent: Intent?) {
        val sala = intent?.getStringExtra(Avisos.EXTRA_SALA)
        if (esIdSala(sala)) sesion.salaPendiente.value = sala
    }

    // Con la app visible, sincronización continua; fuera de pantalla, el servicio o el trabajo periódico.
    override fun onStart() {
        super.onStart()
        sesion.entrarEnPantalla()
    }

    override fun onStop() {
        super.onStop()
        sesion.salirDePantalla()
    }
}
