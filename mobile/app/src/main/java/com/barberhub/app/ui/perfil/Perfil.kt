package com.barberhub.app.ui.perfil

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.barberhub.app.data.remoto.CambioPasswordPeticion
import com.barberhub.app.data.remoto.PerfilPeticion
import com.barberhub.app.data.remoto.Usuario
import com.barberhub.app.data.repo.Repositorio
import com.barberhub.app.data.repo.Resultado
import com.barberhub.app.ui.componentes.*
import com.barberhub.app.ui.tema.Bh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class PerfilViewModel(private val repo: Repositorio) : ViewModel() {
    val estado = MutableStateFlow<EstadoUi<Usuario>>(EstadoUi.Cargando)
    val aviso = MutableStateFlow<String?>(null)
    val errores = MutableStateFlow<Map<String, String>>(emptyMap())
    val guardando = MutableStateFlow(false)
    fun urlAvatar(u: Usuario) = repo.urlImagen(u.avatarUrl)

    init { cargar() }
    fun cargar() { viewModelScope.launch { estado.value = repo.yo().aEstado() } }

    private fun <T> guardar(op: suspend () -> Resultado<T>, ok: String, despues: (T) -> Unit = {}) {
        guardando.value = true
        aviso.value = null
        errores.value = emptyMap()
        viewModelScope.launch {
            when (val r = op()) {
                is Resultado.Ok -> { aviso.value = ok; despues(r.datos) }
                is Resultado.Fallo -> {
                    aviso.value = r.error.mensaje
                    errores.value = r.error.detalles.filter { it.campo != null }.associate { it.campo!! to it.mensaje }
                }
            }
            guardando.value = false
        }
    }

    fun guardarDatos(p: PerfilPeticion, alTerminar: () -> Unit) =
        guardar({ repo.actualizarPerfil(p) }, "Datos guardados") { estado.value = EstadoUi.Exito(it); alTerminar() }

    fun cambiarPassword(p: CambioPasswordPeticion, alTerminar: () -> Unit) =
        guardar({ repo.cambiarPassword(p) }, "Contraseña cambiada") { alTerminar() }

    fun subirAvatar(bytes: ByteArray, tipo: String) =
        guardar({ repo.subirAvatar(bytes, tipo) }, "Foto actualizada") { estado.value = EstadoUi.Exito(it) }

    fun quitarAvatar() = guardar({ repo.quitarAvatar() }, "Foto eliminada") { estado.value = EstadoUi.Exito(it) }

    fun cerrarSesion() = repo.cerrarSesion()
}

/** M50 · Perfil, M52 · modificar avatar (hoja) y M55 · cerrar sesión (confirmación). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfilPantalla(vm: PerfilViewModel, alEditar: () -> Unit, alPassword: () -> Unit, alReservas: () -> Unit,
                   alNegocio: () -> Unit, alSalir: () -> Unit) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val aviso by vm.aviso.collectAsStateWithLifecycle()
    var hoja by remember { mutableStateOf(false) }
    var salir by remember { mutableStateOf(false) }
    val contexto = LocalContext.current
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val tipo = contexto.contentResolver.getType(uri) ?: "image/jpeg"
            contexto.contentResolver.openInputStream(uri)?.use { vm.subirAvatar(it.readBytes(), tipo) }
        }
    }
    PantallaEstado(estado, vm::cargar, Modifier.fillMaxSize()) { u ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Perfil", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(u.iniciales, vm.urlAvatar(u), 64.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(u.nombreCompleto, style = MaterialTheme.typography.titleMedium)
                    Text(u.email ?: "", color = Bh.Gris)
                }
            }
            aviso?.let { CajaInfo(it) }
            Tarjeta {
                Opcion(Icons.Outlined.Person, "Editar datos personales", onClick = alEditar)
                Opcion(Icons.Outlined.PhotoCamera, "Cambiar foto de perfil") { hoja = true }
                Opcion(Icons.Outlined.Lock, "Cambiar contraseña", onClick = alPassword)
            }
            Tarjeta {
                Opcion(Icons.Outlined.CalendarMonth, "Reservas futuras", onClick = alReservas)
                Opcion(Icons.Outlined.History, "Historial de servicios", onClick = alReservas)
                Opcion(Icons.Outlined.Info, "Sobre el negocio", onClick = alNegocio)
            }
            Tarjeta { Opcion(Icons.AutoMirrored.Outlined.Logout, "Cerrar sesión", color = Bh.Rojo) { salir = true } }
        }
        if (hoja) ModalBottomSheet(onDismissRequest = { hoja = false }) {
            Column(Modifier.padding(20.dp, 0.dp, 20.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Foto de perfil", style = MaterialTheme.typography.titleMedium)
                BotonPrimario("Elegir de la galería", {
                    hoja = false
                    selector.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
                if (u.avatarUrl != null) BotonSecundario("Quitar foto", { hoja = false; vm.quitarAvatar() })
                Text("JPG o PNG, máximo 2 MB.", color = Bh.Gris, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (salir) AlertDialog(onDismissRequest = { salir = false }, title = { Text("¿Cerrar sesión?") },
            text = { Text("Tendrás que volver a entrar con tu email y contraseña.") },
            confirmButton = { TextButton({ salir = false; vm.cerrarSesion(); alSalir() }) { Text("Cerrar sesión", color = Bh.Rojo) } },
            dismissButton = { TextButton({ salir = false }) { Text("Cancelar") } })
    }
}

@Composable
private fun Opcion(icono: ImageVector, texto: String, color: androidx.compose.ui.graphics.Color = Bh.Carbon, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icono, null, tint = color)
        Spacer(Modifier.width(12.dp))
        Text(texto, color = color, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Bh.Gris)
    }
}

/** M51 · Editar datos personales. */
@Composable
fun EditarPerfilPantalla(vm: PerfilViewModel, alVolver: () -> Unit) {
    val u = (vm.estado.collectAsStateWithLifecycle().value as? EstadoUi.Exito)?.datos ?: return
    val errores by vm.errores.collectAsStateWithLifecycle()
    val aviso by vm.aviso.collectAsStateWithLifecycle()
    val guardando by vm.guardando.collectAsStateWithLifecycle()
    var nombre by remember { mutableStateOf(u.nombre) }
    var apellidos by remember { mutableStateOf(u.apellidos) }
    var email by remember { mutableStateOf(u.email ?: "") }
    var telefono by remember { mutableStateOf(u.telefono ?: "") }
    LaunchedEffect(Unit) { vm.aviso.value = null }
    Column(Modifier.fillMaxSize().imePadding()) {
        BarraSuperior("Editar datos personales", alVolver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (errores.isNotEmpty() || (aviso != null && aviso != "Datos guardados")) aviso?.let { CajaError(it) }
            CampoTexto(nombre, { nombre = it }, "Nombre", errores["nombre"])
            CampoTexto(apellidos, { apellidos = it }, "Apellidos", errores["apellidos"])
            CampoTexto(email, { email = it }, "Email", errores["email"], teclado = KeyboardType.Email)
            CampoTexto(telefono, { telefono = it }, "Teléfono", errores["telefono"], teclado = KeyboardType.Phone)
        }
        Box(Modifier.padding(20.dp)) {
            BotonPrimario("Guardar cambios", { vm.guardarDatos(PerfilPeticion(nombre.trim(), apellidos.trim(), email.trim(),
                telefono.trim().ifBlank { null }), alVolver) }, cargando = guardando)
        }
    }
}

/** M53 · Cambiar contraseña y M54 · errores. */
@Composable
fun CambiarPasswordPantalla(vm: PerfilViewModel, alVolver: () -> Unit) {
    val errores by vm.errores.collectAsStateWithLifecycle()
    val aviso by vm.aviso.collectAsStateWithLifecycle()
    val guardando by vm.guardando.collectAsStateWithLifecycle()
    var actual by remember { mutableStateOf("") }
    var nueva by remember { mutableStateOf("") }
    var repetida by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.aviso.value = null }
    Column(Modifier.fillMaxSize().imePadding()) {
        BarraSuperior("Cambiar contraseña", alVolver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (aviso != null && aviso != "Contraseña cambiada") CajaError(aviso!!)
            CampoTexto(actual, { actual = it }, "Contraseña actual", errores["passwordActual"], contrasena = true)
            CampoTexto(nueva, { nueva = it }, "Nueva contraseña", errores["passwordNueva"], contrasena = true)
            CampoTexto(repetida, { repetida = it }, "Repite la nueva contraseña", errores["passwordRepetida"], contrasena = true)
            Text("Mínimo 8 caracteres, con letras y números.", color = Bh.Gris, style = MaterialTheme.typography.bodySmall)
        }
        Box(Modifier.padding(20.dp)) {
            BotonPrimario("Cambiar contraseña", { vm.cambiarPassword(CambioPasswordPeticion(actual, nueva, repetida), alVolver) },
                cargando = guardando)
        }
    }
}
