package com.barberhub.app.data.remoto

import kotlinx.serialization.Serializable

/*
 * DTOs tipados escritos a partir de api/barberhub_openapi.yaml (SDD): mismos nombres de
 * esquema y de campo. ContratoDtoTest lee todos los ejemplos del contrato con estas clases
 * en modo estricto (sin claves desconocidas) para detectar cualquier desajuste.
 * Fechas "AAAA-MM-DD" y horas "HH:MM" viajan como String y se formatean en la UI.
 */

@Serializable data class ErrorRespuesta(val error: ErrorCuerpo)
@Serializable data class ErrorCuerpo(val codigo: String, val mensaje: String, val detalles: List<DetalleError> = emptyList())
@Serializable data class DetalleError(val campo: String? = null, val mensaje: String)
@Serializable data class Mensaje(val mensaje: String)

// ---- Auth / Usuarios
@Serializable data class LoginPeticion(val email: String, val password: String)
@Serializable data class RegistroPeticion(
    val nombre: String, val apellidos: String, val email: String, val password: String,
    val telefono: String?, val aceptaPrivacidad: Boolean,
)
@Serializable data class AuthRespuesta(val token: String, val tipo: String, val expiraEn: Long, val usuario: Usuario)
@Serializable data class Usuario(
    val id: Int, val nombre: String, val apellidos: String, val email: String?, val telefono: String?,
    val avatarUrl: String?, val rol: String, val estado: String, val barberiaId: Int?, val fechaRegistro: String,
) {
    val nombreCompleto get() = "$nombre $apellidos"
    val iniciales get() = "${nombre.take(1)}${apellidos.take(1)}".uppercase()
}
@Serializable data class PerfilPeticion(val nombre: String, val apellidos: String, val email: String, val telefono: String?)
@Serializable data class CambioPasswordPeticion(val passwordActual: String, val passwordNueva: String, val passwordRepetida: String)

// ---- Barbería
@Serializable data class DiaHorario(val dia: String, val abierto: Boolean, val horaApertura: String?, val horaCierre: String?)
@Serializable data class Barberia(
    val id: Int, val nombre: String, val descripcion: String?, val direccion: String, val telefono: String,
    val email: String, val intervaloMin: Int, val horario: List<DiaHorario>,
)
@Serializable data class DiaEspecial(
    val id: Int, val fecha: String, val cerrado: Boolean, val horaApertura: String?, val horaCierre: String?,
    val descripcion: String,
)

// ---- Catálogo y barberos
@Serializable data class Servicio(
    val id: Int, val nombre: String, val descripcion: String, val precio: Double, val duracionMin: Int, val activo: Boolean,
)
@Serializable data class Barbero(
    val id: Int, val nombre: String, val apellidos: String, val nombreCompleto: String, val fotoUrl: String?,
    val especialidad: String?, val activo: Boolean,
) {
    val iniciales get() = "${nombre.take(1)}${apellidos.take(1)}".uppercase()
}

@Serializable data class JornadaDia(val dia: String, val trabaja: Boolean, val horaInicio: String?, val horaFin: String?)
@Serializable data class JornadaSemanal(val barberoId: Int, val dias: List<JornadaDia>)

// ---- Disponibilidad
@Serializable data class Franja(val horaInicio: String, val horaFin: String, val estado: String)
@Serializable data class Disponibilidad(
    val servicioId: Int, val servicio: String, val duracionMin: Int, val barberoId: Int, val barbero: String,
    val fecha: String, val abierto: Boolean, val trabaja: Boolean, val motivo: String?, val horaApertura: String?,
    val horaCierre: String?, val horaInicio: String?, val horaFin: String?, val intervaloMin: Int,
    val franjas: List<Franja>,
)
@Serializable data class BarberoDisponible(
    val barbero: Barbero, val trabaja: Boolean, val motivo: String?, val franjasLibres: Int, val primeraLibre: String?,
)
@Serializable data class DisponibilidadBarberos(val servicioId: Int, val fecha: String, val barberos: List<BarberoDisponible>)

// ---- Reservas
@Serializable data class ServicioResumen(val id: Int, val nombre: String, val duracionMin: Int)
@Serializable data class BarberoResumen(val id: Int, val nombreCompleto: String, val fotoUrl: String?)
@Serializable data class ClienteResumen(val id: Int, val nombreCompleto: String, val email: String?, val telefono: String?)
@Serializable data class CreadorResumen(val id: Int, val nombreCompleto: String, val rol: String)
@Serializable data class Reserva(
    val id: Int, val codigo: String, val fecha: String, val horaInicio: String, val horaFin: String,
    val estado: String, val origen: String, val precio: Double, val observaciones: String?,
    val servicio: ServicioResumen, val barbero: BarberoResumen, val cliente: ClienteResumen,
    val creadaPor: CreadorResumen, val fechaCreacion: String, val fechaCancelacion: String?,
)
@Serializable data class ListaReservas(val total: Int, val limite: Int, val desplazamiento: Int, val reservas: List<Reserva>)
/** CLIENTE: sin clienteId ni origen (el servidor pone APP). */
@Serializable data class ReservaPeticion(val servicioId: Int, val barberoId: Int, val fecha: String, val horaInicio: String)
