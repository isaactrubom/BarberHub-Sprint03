package com.barberhub.app.ui.componentes

import com.barberhub.app.data.repo.ApiError
import com.barberhub.app.data.repo.Resultado

/** Los 4 estados de toda pantalla que consume la API (guía del Sprint 03). */
sealed interface EstadoUi<out T> {
    data object Cargando : EstadoUi<Nothing>
    data class Exito<T>(val datos: T) : EstadoUi<T>
    data class Error(val error: ApiError) : EstadoUi<Nothing>
    data class Vacio(val mensaje: String) : EstadoUi<Nothing>
}

fun <T> Resultado<T>.aEstado(vacio: (T) -> String? = { null }): EstadoUi<T> = when (this) {
    is Resultado.Ok -> vacio(datos)?.let { EstadoUi.Vacio(it) } ?: EstadoUi.Exito(datos)
    is Resultado.Fallo -> EstadoUi.Error(error)
}
