package com.barberhub.app.ui.reserva

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberhub.app.data.remoto.Disponibilidad
import com.barberhub.app.ui.componentes.*
import com.barberhub.app.ui.tema.Bh
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.TextStyle

@Composable
private fun ResumenServicio(vm: ReservaViewModel, alCambiar: () -> Unit) {
    val s by vm.servicio.collectAsStateWithLifecycle()
    val b by vm.barbero.collectAsStateWithLifecycle()
    s?.let {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Bh.Superficie).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Bh.DoradoSuave), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ContentCut, null, tint = Color(0xFF8A6D3B), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(it.nombre, fontWeight = FontWeight.SemiBold)
                Text("${it.duracionMin} min · ${Formatos.precio(it.precio)} orientativo" + (b?.let { x -> " · ${x.nombreCompleto}" } ?: ""),
                    color = Bh.Gris, style = MaterialTheme.typography.bodySmall)
            }
            Enlace("Cambiar", alCambiar)
        }
    }
}

/** Paso 1 (nuevo en Sprint 03) · Elegir barbero. */
@Composable
fun ElegirBarberoPantalla(vm: ReservaViewModel, alVolver: () -> Unit, alSiguiente: () -> Unit) {
    val estado by vm.barberos.collectAsStateWithLifecycle()
    val elegido by vm.barbero.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Nueva reserva", alVolver)
        PasosReserva(0)
        Column(Modifier.padding(20.dp, 16.dp, 20.dp, 0.dp)) { ResumenServicio(vm, alVolver) }
        Text("¿Con quién quieres reservar?", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(20.dp, 16.dp, 20.dp, 4.dp))
        Text("Cada barbero tiene su propia agenda: si uno está ocupado, puede que otro tenga hueco a la misma hora.",
            color = Bh.Gris, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp))
        PantallaEstado(estado, vm::cargarBarberos, Modifier.weight(1f)) { lista ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(lista, key = { it.barbero.id }) { d ->
                    val sel = elegido?.id == d.barbero.id
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Bh.Superficie)
                        .border(if (sel) BorderStroke(2.dp, Bh.Azul) else BorderStroke(1.dp, Bh.Borde), RoundedCornerShape(16.dp))
                        .clickable { vm.elegirBarbero(d.barbero) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(d.barbero.iniciales, null, 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.barbero.nombreCompleto, style = MaterialTheme.typography.titleMedium)
                            d.barbero.especialidad?.let { Text(it, color = Bh.Gris, style = MaterialTheme.typography.bodySmall) }
                            Text(if (!d.trabaja) "Hoy: ${Formatos.motivo(d.motivo).lowercase()}"
                                 else if (d.franjasLibres == 0) "Hoy: sin horas libres"
                                 else "Hoy: ${d.franjasLibres} horas libres · desde las ${d.primeraLibre}",
                                color = if (d.trabaja && d.franjasLibres > 0) Bh.Verde else Bh.Gris,
                                style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                        }
                        if (sel) Icon(Icons.Filled.Check, null, tint = Bh.Azul)
                    }
                }
            }
        }
        Box(Modifier.padding(20.dp)) {
            BotonPrimario(elegido?.let { "Continuar con ${it.nombre}" } ?: "Elige un barbero", alSiguiente, habilitado = elegido != null)
        }
    }
}

/** Paso 2 · M20 Fecha (calendario: solo días en que la barbería abre y el barbero trabaja). */
@Composable
fun ElegirFechaPantalla(vm: ReservaViewModel, alVolver: () -> Unit, alSiguiente: () -> Unit) {
    val fecha by vm.fecha.collectAsStateWithLifecycle()
    vm.jornada.collectAsStateWithLifecycle().value   // recompone al llegar la jornada del barbero
    vm.festivos.collectAsStateWithLifecycle().value
    var mes by remember { mutableStateOf(YearMonth.now()) }
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Nueva reserva", alVolver)
        PasosReserva(1)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ResumenServicio(vm, alVolver)
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(mes.month.getDisplayName(TextStyle.FULL_STANDALONE, Formatos.ES).replaceFirstChar { it.titlecase() } + " ${mes.year}",
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { mes = mes.minusMonths(1) }, enabled = mes > YearMonth.now()) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior")
                    }
                    IconButton(onClick = { mes = mes.plusMonths(1) }, enabled = mes < YearMonth.now().plusMonths(2)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente")
                    }
                }
                Row { listOf("L", "M", "X", "J", "V", "S", "D").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = Bh.Gris, style = MaterialTheme.typography.labelMedium)
                } }
                val primero = mes.atDay(1)
                val huecos = primero.dayOfWeek.value - 1
                val dias = (1..mes.lengthOfMonth()).map { mes.atDay(it) }
                (List(huecos) { null } + dias).chunked(7).forEach { semana ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        semana.forEach { d -> Box(Modifier.weight(1f).height(42.dp), contentAlignment = Alignment.Center) {
                            if (d != null) {
                                val ok = vm.diaReservable(d)
                                val sel = d == fecha
                                Box(Modifier.size(38.dp).clip(CircleShape)
                                    .background(if (sel) Bh.Carbon else if (d == LocalDate.now()) Bh.DoradoSuave else Color.Transparent)
                                    .clickable(enabled = ok) { vm.elegirFecha(d) }, contentAlignment = Alignment.Center) {
                                    Text("${d.dayOfMonth}", color = if (sel) Color.White else if (ok) Bh.Carbon else Bh.GrisClaro,
                                        textDecoration = if (!ok && !d.isBefore(LocalDate.now())) TextDecoration.LineThrough else null,
                                        fontWeight = if (sel || d == LocalDate.now()) FontWeight.Bold else null)
                                }
                            }
                        } }
                        repeat(7 - semana.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text("Dorado = hoy · Tachado = cerrado o el barbero no trabaja", color = Bh.Gris, style = MaterialTheme.typography.bodySmall)
            }
            CajaInfo("Toca un día para ver las horas libres de ${vm.barbero.collectAsStateWithLifecycle().value?.nombre ?: "tu barbero"}.")
        }
        Box(Modifier.padding(20.dp)) {
            BotonPrimario(fecha?.let { "Continuar · " + Formatos.fechaLarga(it.toString()) } ?: "Selecciona un día", alSiguiente,
                habilitado = fecha != null)
        }
    }
}

/** Paso 3 · M22/M23 Hora y M24 franja ocupada (error). */
@Composable
fun ElegirHoraPantalla(vm: ReservaViewModel, alVolver: () -> Unit, alCambiarDia: () -> Unit, alSiguiente: () -> Unit) {
    val estado by vm.horas.collectAsStateWithLifecycle()
    val franja by vm.franja.collectAsStateWithLifecycle()
    val error by vm.errorReserva.collectAsStateWithLifecycle()
    val fecha by vm.fecha.collectAsStateWithLifecycle()
    DisposableEffect(fecha) {
        vm.cargarHoras()
        vm.iniciarSondeo()
        onDispose { vm.pararSondeo() }
    }
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Nueva reserva", alVolver)
        PasosReserva(2)
        PantallaEstado(estado, { vm.cargarHoras() }, Modifier.weight(1f)) { d ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CabeceraHoras(d, alCambiarDia)
                error?.let { CajaError(it) }
                CajaInfo("Las horas ocupadas incluyen las reservas hechas por teléfono o en el local con ${d.barbero}.")
                if (d.fecha == LocalDate.now().toString()) Text(
                    "Las horas anteriores a las ${LocalTime.now().withSecond(0).withNano(0)} ya han pasado.",
                    color = Bh.Gris, style = MaterialTheme.typography.bodySmall)
                listOf("MAÑANA" to d.franjas.filter { it.horaInicio < "14:00" }, "TARDE" to d.franjas.filter { it.horaInicio >= "14:00" })
                    .filter { it.second.isNotEmpty() }.forEach { (titulo, lista) ->
                        Text(titulo, style = MaterialTheme.typography.labelMedium, color = Bh.Gris)
                        lista.chunked(4).forEach { fila ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                fila.forEach { f -> FranjaChip(f.horaInicio, f.estado, franja?.horaInicio == f.horaInicio,
                                    { vm.elegirFranja(f) }, Modifier.weight(1f)) }
                                repeat(4 - fila.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Leyenda(Bh.Superficie, "Libre"); Leyenda(Bh.Azul, "Seleccionada"); Leyenda(Bh.Fondo, "Ocupada")
                }
            }
        }
        Box(Modifier.padding(20.dp)) {
            BotonPrimario(franja?.let { "Continuar · ${it.horaInicio}" } ?: "Elige una hora", alSiguiente, habilitado = franja != null)
        }
    }
}

@Composable
private fun CabeceraHoras(d: Disponibilidad, alCambiarDia: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(Formatos.fechaLarga(d.fecha), style = MaterialTheme.typography.titleMedium)
            Text("${d.servicio} · ${d.duracionMin} min · ${d.barbero}", color = Bh.Gris, style = MaterialTheme.typography.bodySmall)
        }
        Enlace("Cambiar día", alCambiarDia)
    }
}

@Composable
private fun Leyenda(color: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(color).border(1.dp, Bh.Borde, RoundedCornerShape(4.dp)))
        Text(" $texto", style = MaterialTheme.typography.bodySmall)
    }
}

/** Paso 4 · M25 Revisar y confirmar. */
@Composable
fun RevisarPantalla(vm: ReservaViewModel, nombreCliente: String, alVolver: () -> Unit, alConfirmada: (Int) -> Unit) {
    val s by vm.servicio.collectAsStateWithLifecycle()
    val b by vm.barbero.collectAsStateWithLifecycle()
    val f by vm.fecha.collectAsStateWithLifecycle()
    val h by vm.franja.collectAsStateWithLifecycle()
    val creando by vm.creando.collectAsStateWithLifecycle()
    val error by vm.errorReserva.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Revisa tu reserva", alVolver)
        PasosReserva(3)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            error?.let { CajaError(it) }
            Tarjeta {
                FilaDato("Servicio", s?.nombre ?: "")
                FilaDato("Barbero", b?.nombreCompleto ?: "")
                FilaDato("Fecha", f?.let { Formatos.fechaLarga(it.toString()) } ?: "")
                FilaDato("Hora", h?.let { "${it.horaInicio} – ${it.horaFin}" } ?: "")
                FilaDato("Duración", "${s?.duracionMin ?: 0} min")
                FilaDato("Precio orientativo", s?.let { Formatos.precio(it.precio) } ?: "")
                FilaDato("Cliente", nombreCliente)
            }
            CajaInfo("Al confirmar, la franja de las ${h?.horaInicio} con ${b?.nombre} queda reservada para ti y deja de estar " +
                "disponible para otros clientes y para recepción.")
        }
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BotonPrimario("Confirmar reserva", { vm.confirmar({ alConfirmada(it.id) }, alVolver) }, cargando = creando)
            Enlace("Cambiar hora", alVolver)
        }
    }
}

/** M26 · Reserva confirmada. */
@Composable
fun ConfirmadaPantalla(vm: ReservaViewModel, alMisReservas: () -> Unit, alInicio: () -> Unit) {
    val r by vm.creada.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(32.dp))
        Box(Modifier.size(72.dp).clip(CircleShape).background(Bh.VerdeSuave), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, tint = Bh.Verde, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("¡Reserva confirmada!", style = MaterialTheme.typography.headlineMedium)
        Text("Te esperamos en Navaja Studio. Ya aparece en la agenda de la barbería.", color = Bh.Gris,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(20.dp))
        r?.let {
            Tarjeta {
                FilaDato("Código", it.codigo)
                FilaDato("Servicio", it.servicio.nombre)
                FilaDato("Barbero", it.barbero.nombreCompleto)
                FilaDato("Fecha", Formatos.fechaLarga(it.fecha))
                FilaDato("Hora", "${it.horaInicio} – ${it.horaFin}")
                FilaDato("Precio orientativo", Formatos.precio(it.precio))
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Estado", color = Bh.Gris, modifier = Modifier.weight(1f)); ChipEstado(it.estado)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        BotonPrimario("Ver mis reservas", alMisReservas)
        Enlace("Volver al inicio", alInicio)
    }
}
