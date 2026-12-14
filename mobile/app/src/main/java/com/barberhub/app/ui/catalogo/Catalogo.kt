package com.barberhub.app.ui.catalogo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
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
import com.barberhub.app.data.remoto.Barberia
import com.barberhub.app.data.remoto.Servicio
import com.barberhub.app.data.remoto.Usuario
import com.barberhub.app.data.repo.Repositorio
import com.barberhub.app.data.repo.Resultado
import com.barberhub.app.ui.componentes.*
import com.barberhub.app.ui.tema.Bh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

class CatalogoViewModel(private val repo: Repositorio) : ViewModel() {
    private val _servicios = MutableStateFlow<EstadoUi<List<Servicio>>>(EstadoUi.Cargando)
    val servicios: StateFlow<EstadoUi<List<Servicio>>> = _servicios
    val usuario = MutableStateFlow<Usuario?>(null)
    val barberia = MutableStateFlow<Barberia?>(null)

    init { cargar() }

    fun cargar() {
        _servicios.value = EstadoUi.Cargando
        viewModelScope.launch {
            _servicios.value = repo.servicios().aEstado { if (it.isEmpty()) "Ahora mismo no hay servicios disponibles" else null }
            (repo.yo() as? Resultado.Ok)?.let { usuario.value = it.datos }
            (repo.barberia() as? Resultado.Ok)?.let { barberia.value = it.datos }
        }
    }
}

/** M10 · Catálogo de servicios (M12 cargando, M13 vacío, M60 sin conexión). */
@Composable
fun CatalogoPantalla(vm: CatalogoViewModel, alElegir: (Servicio) -> Unit, alNegocio: () -> Unit) {
    val estado by vm.servicios.collectAsStateWithLifecycle()
    val usuario by vm.usuario.collectAsStateWithLifecycle()
    val barberia by vm.barberia.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(20.dp, 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Hola, ${usuario?.nombre ?: ""}", style = MaterialTheme.typography.headlineMedium)
                Text("¿Qué te hacemos hoy?", color = Bh.Gris)
            }
            usuario?.let { Avatar(it.iniciales) }
        }
        barberia?.let { b ->
            val hoy = b.horario[LocalDate.now().dayOfWeek.value - 1]
            Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Bh.Superficie)
                .clickable(onClick = alNegocio).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (hoy.abierto) Bh.Verde else Bh.Rojo))
                Spacer(Modifier.width(10.dp))
                Text("${b.nombre} · " + if (hoy.abierto) "Abierto hoy ${hoy.horaApertura}–${hoy.horaCierre}" else "Cerrado hoy",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Bh.Gris)
            }
        }
        PantallaEstado(estado, vm::cargar) { lista ->
            LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("Servicios", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Text("${lista.size} disponibles", color = Bh.Gris, style = MaterialTheme.typography.bodySmall)
                    }
                }
                items(lista, key = { it.id }) { s -> TarjetaServicio(s) { alElegir(s) } }
            }
        }
    }
}

@Composable
private fun TarjetaServicio(s: Servicio, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Bh.Superficie).clickable(onClick = onClick)
        .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Bh.DoradoSuave), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.ContentCut, null, tint = Color(0xFF8A6D3B))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(s.nombre, style = MaterialTheme.typography.titleMedium)
            Text(s.descripcion, color = Bh.Gris, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Icon(Icons.Outlined.Schedule, null, Modifier.size(14.dp), tint = Bh.Gris)
                Text(" ${s.duracionMin} min", style = MaterialTheme.typography.bodySmall, color = Bh.Gris)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Formatos.precio(s.precio), style = MaterialTheme.typography.titleMedium)
            Text("orientativo", color = Bh.Gris, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** M11 · Detalle de servicio. */
@Composable
fun DetalleServicioPantalla(s: Servicio, alVolver: () -> Unit, alReservar: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Detalle del servicio", alVolver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Bh.Carbon).padding(20.dp)) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Bh.Dorado), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ContentCut, null, tint = Bh.Carbon)
                }
                Spacer(Modifier.height(12.dp))
                Text(s.nombre, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    listOf("${s.duracionMin} MIN", "${Formatos.precio(s.precio)} ORIENTATIVO").forEach {
                        Text(it, Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF3A3A3C))
                            .padding(horizontal = 8.dp, vertical = 4.dp), color = Bh.Dorado, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text("Descripción", style = MaterialTheme.typography.titleMedium)
            Text(s.descripcion, style = MaterialTheme.typography.bodyLarge)
            Tarjeta {
                FilaDato("Duración", "${s.duracionMin} minutos")
                FilaDato("Precio orientativo", Formatos.precio(s.precio))
                FilaDato("Pago", "En el local")
            }
            Text("El precio es orientativo: puede variar según el largo o la dificultad.", color = Bh.Gris,
                style = MaterialTheme.typography.bodySmall)
        }
        Box(Modifier.padding(20.dp)) { BotonPrimario("Reservar este servicio", alReservar) }
    }
}
