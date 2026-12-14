package com.barberhub.app.ui.negocio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.barberhub.app.data.remoto.Barberia
import com.barberhub.app.data.remoto.Barbero
import com.barberhub.app.data.repo.Repositorio
import com.barberhub.app.data.repo.Resultado
import com.barberhub.app.ui.componentes.*
import com.barberhub.app.ui.tema.Bh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class NegocioViewModel(private val repo: Repositorio) : ViewModel() {
    val estado = MutableStateFlow<EstadoUi<Barberia>>(EstadoUi.Cargando)
    val equipo = MutableStateFlow<List<Barbero>>(emptyList())
    init { cargar() }
    fun cargar() {
        estado.value = EstadoUi.Cargando
        viewModelScope.launch {
            estado.value = repo.barberia().aEstado()
            (repo.barberos() as? Resultado.Ok)?.let { equipo.value = it.datos }
        }
    }
}

private val DIAS = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")

/** M40 · Sobre el negocio (horario, contacto y, desde el Sprint 03, el equipo de barberos). */
@Composable
fun NegocioPantalla(vm: NegocioViewModel) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val equipo by vm.equipo.collectAsStateWithLifecycle()
    PantallaEstado(estado, vm::cargar, Modifier.fillMaxSize()) { b ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("SOBRE EL NEGOCIO", color = Bh.Gris, style = MaterialTheme.typography.labelMedium)
            Text(b.nombre, style = MaterialTheme.typography.headlineMedium)
            b.descripcion?.let { Text(it, color = Bh.Gris) }
            Tarjeta {
                Text("Horario", style = MaterialTheme.typography.titleMedium)
                b.horario.forEachIndexed { i, d -> FilaDato(DIAS[i], if (d.abierto) "${d.horaApertura} – ${d.horaCierre}" else "Cerrado") }
            }
            if (equipo.isNotEmpty()) Tarjeta {
                Text("Nuestro equipo", style = MaterialTheme.typography.titleMedium)
                equipo.forEach { x ->
                    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Avatar(x.iniciales, null, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(x.nombreCompleto, style = MaterialTheme.typography.labelLarge)
                            x.especialidad?.let { Text(it, color = Bh.Gris, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
            Tarjeta {
                Text("Contacto", style = MaterialTheme.typography.titleMedium)
                FilaDato("Dirección", b.direccion, negrita = false)
                FilaDato("Teléfono", b.telefono)
                FilaDato("Email", b.email)
            }
            Text("Datos de contacto ficticios (proyecto académico).", color = Bh.Gris, style = MaterialTheme.typography.bodySmall)
        }
    }
}
