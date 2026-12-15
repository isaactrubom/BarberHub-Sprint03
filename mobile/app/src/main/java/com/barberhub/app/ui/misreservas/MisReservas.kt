package com.barberhub.app.ui.misreservas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.barberhub.app.data.remoto.Reserva
import com.barberhub.app.data.repo.Repositorio
import com.barberhub.app.data.repo.Resultado
import com.barberhub.app.ui.componentes.*
import com.barberhub.app.ui.tema.Bh
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Próximas e historial. Se refresca cada 15 s mientras está visible: si recepción cancela o marca la cita, se ve al momento. */
class MisReservasViewModel(private val repo: Repositorio) : ViewModel() {
    val proximas = MutableStateFlow(true)
    val estado = MutableStateFlow<EstadoUi<List<Reserva>>>(EstadoUi.Cargando)
    val refrescando = MutableStateFlow(false)

    fun cambiar(p: Boolean) { proximas.value = p; cargar() }

    fun cargar(silencioso: Boolean = false) {
        if (!silencioso) estado.value = EstadoUi.Cargando
        viewModelScope.launch {
            val r = repo.misReservas(proximas.value)
            if (silencioso && r is Resultado.Fallo && estado.value is EstadoUi.Exito) return@launch
            estado.value = when (r) {
                is Resultado.Ok -> if (r.datos.reservas.isEmpty())
                    EstadoUi.Vacio(if (proximas.value) "No tienes reservas próximas" else "Todavía no tienes historial")
                else EstadoUi.Exito(r.datos.reservas)
                is Resultado.Fallo -> EstadoUi.Error(r.error)
            }
            refrescando.value = false
        }
    }

    suspend fun sondeo() { while (true) { delay(15_000); cargar(silencioso = true) } }
}

/** M30 · Mis reservas próximas, M32 · historial, M33 · lista vacía. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisReservasPantalla(vm: MisReservasViewModel, alAbrir: (Reserva) -> Unit, alNueva: () -> Unit) {
    val proximas by vm.proximas.collectAsStateWithLifecycle()
    val estado by vm.estado.collectAsStateWithLifecycle()
    val refrescando by vm.refrescando.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.cargar(); vm.sondeo() }
    Column(Modifier.fillMaxSize()) {
        Text("Mis reservas", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(20.dp, 16.dp))
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Bh.Borde).padding(4.dp)) {
            listOf(true to "Próximas", false to "Historial").forEach { (p, t) ->
                Text(t, Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (proximas == p) Bh.Superficie else Color.Transparent)
                    .clickable { vm.cambiar(p) }.padding(10.dp), fontWeight = if (proximas == p) FontWeight.Bold else null,
                    color = if (proximas == p) Bh.Carbon else Bh.Gris, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        PullToRefreshBox(refrescando, { vm.refrescando.value = true; vm.cargar(silencioso = true) }, Modifier.weight(1f)) {
            PantallaEstado(estado, { vm.cargar() }, Modifier.fillMaxSize()) { lista ->
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(lista, key = { it.id }) { r -> TarjetaReserva(r) { alAbrir(r) } }
                    if (proximas) item {
                        Text("Toca una reserva para ver el detalle o cancelarla.", color = Bh.Gris, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        BotonSecundario("Nueva reserva", alNueva)
                    }
                }
            }
            if (estado is EstadoUi.Vacio && proximas) Box(Modifier.align(Alignment.BottomCenter).padding(20.dp)) {
                BotonPrimario("Nueva reserva", alNueva)
            }
        }
    }
}

@Composable
private fun TarjetaReserva(r: Reserva, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Bh.Superficie).clickable(onClick = onClick).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.servicio.nombre, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            ChipEstado(r.estado, Formatos.yaPaso(r.fecha, r.horaFin))
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Icon(Icons.Outlined.CalendarToday, null, Modifier.size(16.dp), tint = Bh.Gris)
            Text("  ${Formatos.fechaLarga(r.fecha)} · ${r.horaInicio} – ${r.horaFin}", style = MaterialTheme.typography.bodyMedium)
        }
        Text("con ${r.barbero.nombreCompleto}", color = Bh.Gris, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text(r.codigo, color = Bh.Gris, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Bh.Gris)
        }
    }
}

class DetalleReservaViewModel(private val repo: Repositorio, private val id: Int) : ViewModel() {
    val estado = MutableStateFlow<EstadoUi<Reserva>>(EstadoUi.Cargando)
    val mensaje = MutableStateFlow<String?>(null)
    val cancelando = MutableStateFlow(false)

    init { cargar() }
    fun cargar() { viewModelScope.launch { estado.value = repo.reserva(id).aEstado() } }

    fun cancelar() {
        cancelando.value = true
        viewModelScope.launch {
            when (val r = repo.cancelar(id)) {
                is Resultado.Ok -> { estado.value = EstadoUi.Exito(r.datos); mensaje.value = "Reserva cancelada. La hora vuelve a estar libre." }
                is Resultado.Fallo -> mensaje.value = r.error.completo()
            }
            cancelando.value = false
        }
    }
}

/** M31 · Detalle de reserva, M34 · confirmar cancelación (modal), M35 · reserva cancelada. */
@Composable
fun DetalleReservaPantalla(vm: DetalleReservaViewModel, direccion: String, alVolver: () -> Unit) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val mensaje by vm.mensaje.collectAsStateWithLifecycle()
    val cancelando by vm.cancelando.collectAsStateWithLifecycle()
    var confirmar by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Detalle de reserva", alVolver)
        PantallaEstado(estado, vm::cargar, Modifier.weight(1f)) { r ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.servicio.nombre, style = MaterialTheme.typography.headlineMedium)
                        Text(r.codigo, color = Bh.Gris)
                    }
                    ChipEstado(r.estado, Formatos.yaPaso(r.fecha, r.horaFin))
                }
                mensaje?.let { if (r.estado == "CANCELADA") CajaInfo(it) else CajaError(it) }
                Tarjeta {
                    FilaDato("Fecha", Formatos.fechaLarga(r.fecha))
                    FilaDato("Hora", "${r.horaInicio} – ${r.horaFin}")
                    FilaDato("Duración", "${r.servicio.duracionMin} min")
                    FilaDato("Barbero", r.barbero.nombreCompleto)
                    FilaDato("Precio orientativo", Formatos.precio(r.precio))
                    FilaDato("Origen", when (r.origen) { "APP" -> "App móvil"; "TELEFONO" -> "Por teléfono"; else -> "En el local" })
                    FilaDato("Lugar", direccion, negrita = false)
                }
                if (Formatos.sePuedeCancelar(r.estado, r.fecha, r.horaInicio)) {
                    Text("Si no puedes venir, cancélala para que otra persona pueda usar la hora.", color = Bh.Gris,
                        style = MaterialTheme.typography.bodySmall)
                    Button({ confirmar = true }, Modifier.fillMaxWidth().height(52.dp), enabled = !cancelando,
                        shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Bh.RojoSuave, contentColor = Bh.Rojo)) {
                        Text("Cancelar reserva", style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (confirmar) AlertDialog(onDismissRequest = { confirmar = false },
                    title = { Text("¿Cancelar la reserva?") },
                    text = { Text("${r.servicio.nombre} · ${Formatos.fechaLarga(r.fecha)} · ${r.horaInicio} con ${r.barbero.nombreCompleto}. " +
                        "La hora quedará libre para otros clientes.") },
                    confirmButton = { TextButton({ confirmar = false; vm.cancelar() }) { Text("Sí, cancelar", color = Bh.Rojo) } },
                    dismissButton = { TextButton({ confirmar = false }) { Text("Volver") } })
            }
        }
    }
}
