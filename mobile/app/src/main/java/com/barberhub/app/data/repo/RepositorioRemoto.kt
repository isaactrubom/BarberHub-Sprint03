package com.barberhub.app.data.repo

import com.barberhub.app.data.local.AlmacenSesion
import com.barberhub.app.data.remoto.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Implementación real: Retrofit contra la API compartida con la app de escritorio. */
class RepositorioRemoto(private val sesion: AlmacenSesion, private val urlBase: String) : Repositorio {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = true }

    /** Avisa a la navegación cuando el token deja de ser válido para volver al login. */
    val sesionCaducada: SharedFlow<Unit> get() = _sesionCaducada
    private val _sesionCaducada = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val api: BarberHubApi = Retrofit.Builder()
        .baseUrl(urlBase)
        .client(OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { cadena ->
                val token = sesion.token
                val peticion = cadena.request().newBuilder().header("Accept", "application/json")
                if (token != null) peticion.header("Authorization", "Bearer $token")
                cadena.proceed(peticion.build())
            }
            .build())
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(BarberHubApi::class.java)

    override val esDemo = false
    override fun haySesion() = sesion.token != null
    override fun cerrarSesion() = sesion.cerrar()
    override fun urlImagen(ruta: String?) = ruta?.let { urlBase.trimEnd('/') + it }

    /** Gestión centralizada de errores: red, HTTP con cuerpo del contrato y respuestas no válidas. */
    private suspend fun <T> llamar(bloque: suspend BarberHubApi.() -> T): Resultado<T> = try {
        Resultado.Ok(api.bloque())
    } catch (e: HttpException) {
        val cuerpo = e.response()?.errorBody()?.string()
        val error = runCatching { json.decodeFromString<ErrorRespuesta>(cuerpo!!).error }
            .map { ApiError(it.codigo, it.mensaje, it.detalles, e.code()) }
            .getOrElse { ApiError("ERROR_INTERNO", "El servidor ha respondido con un error (${e.code()})", http = e.code()) }
        if (error.sesionCaducada) {
            sesion.cerrar()
            _sesionCaducada.tryEmit(Unit)
        }
        Resultado.Fallo(error)
    } catch (e: IOException) {
        Resultado.Fallo(ApiError(ApiError.SIN_CONEXION,
            "No hay conexión con BarberHub. Comprueba tu conexión a internet e inténtalo de nuevo."))
    } catch (e: kotlinx.serialization.SerializationException) {
        Resultado.Fallo(ApiError("RESPUESTA_NO_VALIDA", "La respuesta del servidor no cumple el contrato"))
    }

    private suspend fun entrar(bloque: suspend BarberHubApi.() -> AuthRespuesta): Resultado<Usuario> =
        when (val r = llamar(bloque)) {
            is Resultado.Ok -> {
                if (r.datos.usuario.rol != "CLIENTE") {
                    Resultado.Fallo(ApiError("SIN_PERMISO", "Esta app es para clientes. Recepción usa la aplicación de escritorio."))
                } else {
                    sesion.token = r.datos.token
                    Resultado.Ok(r.datos.usuario)
                }
            }
            is Resultado.Fallo -> r
        }

    override suspend fun login(email: String, password: String) = entrar { login(LoginPeticion(email, password)) }
    override suspend fun registro(p: RegistroPeticion) = entrar { registro(p) }
    override suspend fun yo() = llamar { yo() }
    override suspend fun actualizarPerfil(p: PerfilPeticion) = llamar { actualizarPerfil(p) }
    override suspend fun cambiarPassword(p: CambioPasswordPeticion) = llamar { cambiarPassword(p) }
    override suspend fun subirAvatar(bytes: ByteArray, tipo: String) = llamar {
        val extension = if (tipo == "image/png") "png" else "jpg"
        subirAvatar(MultipartBody.Part.createFormData("archivo", "avatar.$extension",
            bytes.toRequestBody(tipo.toMediaType())))
    }
    override suspend fun quitarAvatar() = llamar { quitarAvatar() }
    override suspend fun barberia() = llamar { barberia() }
    override suspend fun diasEspeciales() = llamar { diasEspeciales() }
    override suspend fun servicios() = llamar { servicios() }
    override suspend fun servicio(id: Int) = llamar { servicio(id) }
    override suspend fun barberos() = llamar { barberos() }
    override suspend fun jornada(barberoId: Int) = llamar { jornada(barberoId) }
    override suspend fun barberosDisponibles(servicioId: Int, fecha: String) = llamar { barberosDisponibles(servicioId, fecha) }
    override suspend fun disponibilidad(servicioId: Int, barberoId: Int, fecha: String) =
        llamar { disponibilidad(servicioId, barberoId, fecha) }
    override suspend fun crearReserva(p: ReservaPeticion) = llamar { crearReserva(p) }
    override suspend fun reserva(id: Int) = llamar { reserva(id) }
    override suspend fun cancelar(id: Int) = llamar { cancelar(id) }
    override suspend fun misReservas(proximas: Boolean) = llamar { misReservas(if (proximas) "proximas" else "historial") }
}
