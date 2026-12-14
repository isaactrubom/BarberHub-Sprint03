package com.barberhub.app.data.repo

import android.content.Context
import com.barberhub.app.data.remoto.*
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Modo demo SIN backend (compilar con -Pbarberhub.demo=true). Devuelve los ejemplos del
 * contrato OpenAPI (exportados a assets/contrato_ejemplos.json), lo que permite desarrollar
 * y enseñar la interfaz en paralelo al servidor. La app muestra "MODO DEMO" en pantalla.
 */
class RepositorioDemo(contexto: Context, private val retardoMs: Long = 300) : Repositorio {

    private val json = Json { ignoreUnknownKeys = true }
    private val ejemplos: JsonObject = json.parseToJsonElement(
        contexto.assets.open("contrato_ejemplos.json").bufferedReader().use { it.readText() }).jsonObject
    private var conectado = false

    private suspend inline fun <reified T> ej(clave: String): Resultado<T> {
        delay(retardoMs)   // que se vea el estado "cargando"
        val valor: JsonElement = ejemplos[clave] ?: return Resultado.Fallo(ApiError("SIN_EJEMPLO", "El contrato no tiene $clave"))
        return Resultado.Ok(json.decodeFromJsonElement(valor))
    }

    override val esDemo = true
    override fun haySesion() = conectado
    override fun cerrarSesion() { conectado = false }
    override fun urlImagen(ruta: String?): String? = null

    override suspend fun login(email: String, password: String): Resultado<Usuario> =
        ej<AuthRespuesta>("POST /auth/login 200 login_ok").also { conectado = it is Resultado.Ok }.let { r ->
            if (r is Resultado.Ok) Resultado.Ok(r.datos.usuario) else r as Resultado.Fallo
        }
    override suspend fun registro(p: RegistroPeticion) = login(p.email, p.password)
    override suspend fun yo() = ej<Usuario>("GET /usuarios/me 200 yo")
    override suspend fun actualizarPerfil(p: PerfilPeticion) = ej<Usuario>("PATCH /usuarios/me 200 perfil_ok")
    override suspend fun cambiarPassword(p: CambioPasswordPeticion) =
        Resultado.Fallo(ApiError("MODO_DEMO", "En modo demo no se puede cambiar la contraseña"))
    override suspend fun subirAvatar(bytes: ByteArray, tipo: String) = yo()
    override suspend fun quitarAvatar() = yo()
    override suspend fun barberia() = ej<Barberia>("GET /barberia 200 barberia")
    override suspend fun diasEspeciales() = ej<List<DiaEspecial>>("GET /barberia/dias-especiales 200 dias_especiales")
    override suspend fun servicios() = ej<List<Servicio>>("GET /servicios 200 servicios")
    override suspend fun servicio(id: Int) = ej<Servicio>("GET /servicios/{id} 200 servicio")
    override suspend fun barberos() = ej<List<Barbero>>("GET /barberos 200 barberos")
    override suspend fun jornada(barberoId: Int) = ej<JornadaSemanal>("GET /barberos/{id}/horario 200 jornada")
    override suspend fun barberosDisponibles(servicioId: Int, fecha: String) =
        ej<DisponibilidadBarberos>("GET /disponibilidad/barberos 200 disp_barberos")
    override suspend fun disponibilidad(servicioId: Int, barberoId: Int, fecha: String) =
        ej<Disponibilidad>("GET /disponibilidad 200 " + if (barberoId == 2) "disp_ruben" else "disp_carlos")
    override suspend fun crearReserva(p: ReservaPeticion) = ej<Reserva>("POST /reservas 201 reserva_creada_app")
    override suspend fun reserva(id: Int) = ej<Reserva>("GET /reservas/{id} 200 reserva_detalle")
    override suspend fun cancelar(id: Int) = ej<Reserva>("POST /reservas/{id}/cancelar 200 reserva_cancelada")
    override suspend fun misReservas(proximas: Boolean) =
        ej<ListaReservas>("GET /usuarios/me/reservas 200 " + if (proximas) "mis_proximas" else "mis_historial")
}
