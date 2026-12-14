package com.barberhub.app.data.remoto

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/** Operaciones del contrato OpenAPI que usa la app de clientes (rol CLIENTE). */
interface BarberHubApi {
    @POST("auth/login") suspend fun login(@Body p: LoginPeticion): AuthRespuesta
    @POST("auth/registro") suspend fun registro(@Body p: RegistroPeticion): AuthRespuesta

    @GET("usuarios/me") suspend fun yo(): Usuario
    @PATCH("usuarios/me") suspend fun actualizarPerfil(@Body p: PerfilPeticion): Usuario
    @PUT("usuarios/me/password") suspend fun cambiarPassword(@Body p: CambioPasswordPeticion): Mensaje
    @Multipart @PUT("usuarios/me/avatar") suspend fun subirAvatar(@Part archivo: MultipartBody.Part): Usuario
    @DELETE("usuarios/me/avatar") suspend fun quitarAvatar(): Usuario

    @GET("barberia") suspend fun barberia(): Barberia
    @GET("barberia/dias-especiales") suspend fun diasEspeciales(): List<DiaEspecial>
    @GET("servicios") suspend fun servicios(): List<Servicio>
    @GET("servicios/{id}") suspend fun servicio(@Path("id") id: Int): Servicio
    @GET("barberos") suspend fun barberos(): List<Barbero>
    @GET("barberos/{id}/horario") suspend fun jornada(@Path("id") id: Int): JornadaSemanal

    @GET("disponibilidad/barberos")
    suspend fun barberosDisponibles(@Query("servicioId") servicioId: Int, @Query("fecha") fecha: String): DisponibilidadBarberos
    @GET("disponibilidad")
    suspend fun disponibilidad(@Query("servicioId") servicioId: Int, @Query("barberoId") barberoId: Int,
                               @Query("fecha") fecha: String): Disponibilidad

    @POST("reservas") suspend fun crearReserva(@Body p: ReservaPeticion): Reserva
    @GET("reservas/{id}") suspend fun reserva(@Path("id") id: Int): Reserva
    @POST("reservas/{id}/cancelar") suspend fun cancelar(@Path("id") id: Int): Reserva
    @GET("usuarios/me/reservas")
    suspend fun misReservas(@Query("tipo") tipo: String, @Query("limite") limite: Int = 50): ListaReservas
}
