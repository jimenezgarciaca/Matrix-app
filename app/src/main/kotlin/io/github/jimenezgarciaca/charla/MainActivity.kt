package io.github.jimenezgarciaca.charla

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.jimenezgarciaca.charla.ui.App
import io.github.jimenezgarciaca.charla.ui.TemaCharla

class MainActivity : ComponentActivity() {
    private val sesion get() = (application as CharlaApp).sesion

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { TemaCharla { App(sesion) } }
    }

    // Sin notificaciones hasta la 0.3: se sincroniza solo con la app visible.
    override fun onStart() {
        super.onStart()
        sesion.empezarSincronizacion()
    }

    override fun onStop() {
        super.onStop()
        sesion.pararSincronizacion()
    }
}
