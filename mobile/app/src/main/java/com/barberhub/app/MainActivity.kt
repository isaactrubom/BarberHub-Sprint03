package com.barberhub.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.barberhub.app.ui.navegacion.LocalContenedor
import com.barberhub.app.ui.navegacion.LocalRepositorio
import com.barberhub.app.ui.navegacion.NavegacionApp
import com.barberhub.app.ui.tema.BarberHubTema

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val contenedor = (application as BarberHubApp).contenedor
        setContent {
            var version by remember { mutableIntStateOf(0) }
            BarberHubTema {
                CompositionLocalProvider(LocalContenedor provides contenedor) {
                    key(version) { CompositionLocalProvider(LocalRepositorio provides contenedor.repositorio) {
                        NavegacionApp(alCambiarServidor = { url ->
                            contenedor.cambiarServidor(url)
                            version++
                        })
                    } }
                }
            }
        }
    }
}
