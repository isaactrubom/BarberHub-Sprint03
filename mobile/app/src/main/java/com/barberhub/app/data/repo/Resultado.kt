package com.barberhub.app.data.repo

import com.barberhub.app.data.remoto.DetalleError

/** Error con el código estable del contrato (FRANJA_OCUPADA, SIN_CONEXION...) y su mensaje para el usuario. */
data class ApiError(val codigo: String, val mensaje: String, val detalles: List<DetalleError> = emptyList(), val http: Int = 0) {
    val sinConexion get() = codigo == SIN_CONEXION
    val sesionCaducada get() = http == 401 && codigo != "CREDENCIALES_INCORRECTAS"
    fun completo() = (listOf(mensaje) + detalles.map { "• ${it.mensaje}" }).joinToString("\n")

    companion object {
        const val SIN_CONEXION = "SIN_CONEXION"
    }
}

/** Resultado de una llamada: o datos o un error tipado (nunca excepciones hacia la UI). */
sealed interface Resultado<out T> {
    data class Ok<T>(val datos: T) : Resultado<T>
    data class Fallo(val error: ApiError) : Resultado<Nothing>
}
