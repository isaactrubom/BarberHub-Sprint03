package com.barberhub.app

import android.content.Context
import com.barberhub.app.data.local.AlmacenSesion
import com.barberhub.app.data.repo.Repositorio
import com.barberhub.app.data.repo.RepositorioDemo
import com.barberhub.app.data.repo.RepositorioRemoto

/** Inyección de dependencias manual: crea el repositorio real o el de demo. */
class AppContenedor(private val contexto: Context) {
    val sesion = AlmacenSesion(contexto)
    val urlApi: String get() = sesion.urlApi ?: BuildConfig.API_URL

    var repositorio: Repositorio = crear()
        private set

    private fun crear(): Repositorio =
        if (BuildConfig.MODO_DEMO) RepositorioDemo(contexto) else RepositorioRemoto(sesion, urlApi)

    /** Cambia el servidor (por ejemplo, la IP del ordenador en la red del aula) y reconstruye el cliente. */
    fun cambiarServidor(url: String) {
        sesion.urlApi = if (url.endsWith("/")) url else "$url/"
        sesion.cerrar()
        repositorio = crear()
    }
}
