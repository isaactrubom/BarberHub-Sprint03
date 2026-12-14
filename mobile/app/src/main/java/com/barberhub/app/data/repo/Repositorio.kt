package com.barberhub.app.data.repo

import com.barberhub.app.data.remoto.*

/** Capa de datos de la app. La UI solo conoce esta interfaz (real o demo). */
interface Repositorio {
    val esDemo: Boolean
    fun haySesion(): Boolean
    fun cerrarSesion()
    fun urlImagen(ruta: String?): String?

    suspend fun login(email: String, password: String): Resultado<Usuario>
    suspend fun registro(p: RegistroPeticion): Resultado<Usuario>
    suspend fun yo(): Resultado<Usuario>
    suspend fun actualizarPerfil(p: PerfilPeticion): Resultado<Usuario>
    suspend fun cambiarPassword(p: CambioPasswordPeticion): Resultado<Mensaje>
    suspend fun subirAvatar(bytes: ByteArray, tipo: String): Resultado<Usuario>
    suspend fun quitarAvatar(): Resultado<Usuario>

    suspend fun barberia(): Resultado<Barberia>
    suspend fun diasEspeciales(): Resultado<List<DiaEspecial>>
    suspend fun servicios(): Resultado<List<Servicio>>
    suspend fun servicio(id: Int): Resultado<Servicio>
    suspend fun barberos(): Resultado<List<Barbero>>
    suspend fun jornada(barberoId: Int): Resultado<JornadaSemanal>
    suspend fun barberosDisponibles(servicioId: Int, fecha: String): Resultado<DisponibilidadBarberos>
    suspend fun disponibilidad(servicioId: Int, barberoId: Int, fecha: String): Resultado<Disponibilidad>

    suspend fun crearReserva(p: ReservaPeticion): Resultado<Reserva>
    suspend fun reserva(id: Int): Resultado<Reserva>
    suspend fun cancelar(id: Int): Resultado<Reserva>
    suspend fun misReservas(proximas: Boolean): Resultado<ListaReservas>
}
