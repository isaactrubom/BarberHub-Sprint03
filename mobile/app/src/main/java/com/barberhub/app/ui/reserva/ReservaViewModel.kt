package com.barberhub.app.ui.reserva

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barberhub.app.data.remoto.*
import com.barberhub.app.data.repo.Repositorio
import com.barberhub.app.data.repo.Resultado
import com.barberhub.app.ui.componentes.EstadoUi
import com.barberhub.app.ui.componentes.aEstado
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Estado compartido del asistente de reserva: Servicio → Barbero → Fecha → Hora → Revisar → Confirmada.
 * La disponibilidad la calcula siempre el servidor (sp_disponibilidad) para el barbero elegido,
 * así es exactamente la misma que ve recepción.
 */
class ReservaViewModel(private val repo: Repositorio, private val servicioId: Int) : ViewModel() {

    val servicio = MutableStateFlow<Servicio?>(null)
    private val _barberos = MutableStateFlow<EstadoUi<List<BarberoDisponible>>>(EstadoUi.Cargando)
    val barberos: StateFlow<EstadoUi<List<BarberoDisponible>>> = _barberos
    val barbero = MutableStateFlow<Barbero?>(null)
    val jornada = MutableStateFlow<JornadaSemanal?>(null)
    val festivos = MutableStateFlow<Set<String>>(emptySet())
    val diasCerrados = MutableStateFlow<Set<Int>>(emptySet())
    val fecha = MutableStateFlow<LocalDate?>(null)
    private val _horas = MutableStateFlow<EstadoUi<Disponibilidad>>(EstadoUi.Cargando)
    val horas: StateFlow<EstadoUi<Disponibilidad>> = _horas
    val franja = MutableStateFlow<Franja?>(null)
    val errorReserva = MutableStateFlow<String?>(null)
    val creando = MutableStateFlow(false)
    val creada = MutableStateFlow<Reserva?>(null)
    private var sondeo: Job? = null

    init {
        viewModelScope.launch {
            (repo.servicio(servicioId) as? Resultado.Ok)?.let { servicio.value = it.datos }
            (repo.barberia() as? Resultado.Ok)?.let { b ->
                diasCerrados.value = b.datos.horario.mapIndexedNotNull { i, d -> if (!d.abierto) i + 1 else null }.toSet()
            }
            (repo.diasEspeciales() as? Resultado.Ok)?.let { l -> festivos.value = l.datos.filter { it.cerrado }.map { it.fecha }.toSet() }
        }
        cargarBarberos()
    }

    /** Barberos activos con sus horas libres HOY para el servicio (orientativo para elegir). */
    fun cargarBarberos() {
        _barberos.value = EstadoUi.Cargando
        viewModelScope.launch {
            _barberos.value = when (val r = repo.barberosDisponibles(servicioId, LocalDate.now().toString())) {
                is Resultado.Ok -> if (r.datos.barberos.isEmpty()) EstadoUi.Vacio("No hay barberos disponibles")
                                   else EstadoUi.Exito(r.datos.barberos)
                is Resultado.Fallo -> EstadoUi.Error(r.error)
            }
        }
    }

    fun elegirBarbero(b: Barbero) {
        barbero.value = b
        fecha.value = null
        jornada.value = null
        viewModelScope.launch { (repo.jornada(b.id) as? Resultado.Ok)?.let { jornada.value = it.datos } }
    }

    /** Un día se puede elegir si no ha pasado, la barbería abre, no es festivo y el barbero trabaja. */
    fun diaReservable(d: LocalDate): Boolean {
        if (d.isBefore(LocalDate.now())) return false
        if (d.dayOfWeek.value in diasCerrados.value) return false
        if (d.toString() in festivos.value) return false
        val j = jornada.value ?: return true
        return j.dias.getOrNull(d.dayOfWeek.value - 1)?.trabaja == true
    }

    fun elegirFecha(d: LocalDate) {
        fecha.value = d
        franja.value = null
    }

    fun cargarHoras(silencioso: Boolean = false) {
        val b = barbero.value ?: return
        val f = fecha.value ?: return
        if (!silencioso) _horas.value = EstadoUi.Cargando
        viewModelScope.launch {
            val r = repo.disponibilidad(servicioId, b.id, f.toString())
            _horas.value = r.aEstado { d ->
                when {
                    !d.trabaja -> "${d.barbero}: ${com.barberhub.app.ui.componentes.Formatos.motivo(d.motivo).lowercase()}."
                    d.franjas.none { it.estado == "LIBRE" } -> "No quedan horas libres con ${d.barbero} ese día. Prueba otro día u otro barbero."
                    else -> null
                }
            }
            // Si la hora elegida ha dejado de estar libre (otra persona la ha reservado), se deselecciona
            val elegida = franja.value
            if (r is Resultado.Ok && elegida != null &&
                r.datos.franjas.none { it.horaInicio == elegida.horaInicio && it.estado == "LIBRE" }) {
                franja.value = null
                errorReserva.value = "La hora de las ${elegida.horaInicio} acaba de ocuparse. Elige otra."
            }
        }
    }

    /** Refresco periódico mientras se elige la hora: las franjas reflejan reservas de otros clientes y de recepción. */
    fun iniciarSondeo() {
        sondeo?.cancel()
        sondeo = viewModelScope.launch {
            while (isActive) {
                delay(20_000)
                cargarHoras(silencioso = true)
            }
        }
    }

    fun pararSondeo() = sondeo?.cancel()

    fun elegirFranja(f: Franja) {
        franja.value = f
        errorReserva.value = null
    }

    fun confirmar(alCrear: (Reserva) -> Unit, alConflicto: () -> Unit) {
        val b = barbero.value ?: return
        val f = fecha.value ?: return
        val h = franja.value ?: return
        creando.value = true
        errorReserva.value = null
        viewModelScope.launch {
            when (val r = repo.crearReserva(ReservaPeticion(servicioId, b.id, f.toString(), h.horaInicio))) {
                is Resultado.Ok -> { creada.value = r.datos; alCrear(r.datos) }
                is Resultado.Fallo -> {
                    errorReserva.value = r.error.completo()
                    if (r.error.codigo == "FRANJA_OCUPADA") {   // M24: vuelve a la hora con las franjas actualizadas
                        franja.value = null
                        cargarHoras()
                        alConflicto()
                    }
                }
            }
            creando.value = false
        }
    }
}
