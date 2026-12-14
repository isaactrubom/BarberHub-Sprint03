package com.barberhub.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.barberhub.app.ui.componentes.*
import com.barberhub.app.ui.navegacion.LocalContenedor
import com.barberhub.app.ui.navegacion.LocalRepositorio
import com.barberhub.app.ui.tema.Bh

/** M01 · Bienvenida. */
@Composable
fun BienvenidaPantalla(alCrearCuenta: () -> Unit, alEntrar: () -> Unit, alCambiarServidor: (String) -> Unit) {
    val contenedor = LocalContenedor.current
    val repo = LocalRepositorio.current
    var dialogo by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Bh.Carbon).systemBarsPadding().padding(24.dp)) {
        Spacer(Modifier.height(32.dp))
        Box(Modifier.size(64.dp).clip(CircleShape).background(Bh.Dorado), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.ContentCut, null, tint = Bh.Carbon)
        }
        Spacer(Modifier.weight(1f))
        Text("BarberHub", style = MaterialTheme.typography.headlineLarge, color = Color.White)
        Spacer(Modifier.height(12.dp))
        Text("Reserva tu corte en Navaja Studio en menos de un minuto. Sin llamadas, sin esperas.",
            color = Color(0xFFD1D1D6), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        listOf("Consulta servicios, duración y precio", "Elige barbero y solo horas realmente libres",
            "Gestiona y cancela tus reservas").forEach {
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, null, tint = Bh.Dorado, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(it, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(28.dp))
        BotonPrimario("Crear cuenta", alCrearCuenta)
        Spacer(Modifier.height(12.dp))
        BotonSecundario("Ya tengo cuenta · Iniciar sesión", alEntrar)
        if (!repo.esDemo) {
            TextButton(onClick = { dialogo = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Servidor: ${contenedor.urlApi}", color = Bh.GrisClaro, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (dialogo) {
        var url by remember { mutableStateOf(contenedor.urlApi) }
        AlertDialog(onDismissRequest = { dialogo = false },
            title = { Text("Servidor de BarberHub") },
            text = {
                Column {
                    Text("Emulador: http://10.0.2.2:8080/api/v1/ · Móvil real: la IP del ordenador con la API.",
                        style = MaterialTheme.typography.bodySmall, color = Bh.Gris)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(url, { url = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                }
            },
            confirmButton = { TextButton(onClick = { alCambiarServidor(url.trim()); dialogo = false }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { dialogo = false }) { Text("Cancelar") } })
    }
}

/** M04 · Iniciar sesión y M05 · error de autenticación. */
@Composable
fun LoginPantalla(vm: AuthViewModel, aviso: String?, alVolver: () -> Unit, alEntrar: () -> Unit, alRegistro: () -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        BarraSuperior("Iniciar sesión", alVolver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Hola de nuevo", style = MaterialTheme.typography.headlineMedium)
            Text("Entra para reservar y ver tus citas.", color = Bh.Gris)
            (vm.error ?: aviso)?.let { CajaError(it) }
            CampoTexto(vm.email, { vm.email = it }, "Email", teclado = KeyboardType.Email)
            CampoTexto(vm.password, { vm.password = it }, "Contraseña", contrasena = true)
        }
        Column(Modifier.padding(20.dp)) {
            BotonPrimario("Entrar", { vm.entrar(alEntrar) }, cargando = vm.cargando)
            Enlace("¿No tienes cuenta? Crear cuenta", alRegistro, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** M02 · Registro y M03 · formulario con errores. */
@Composable
fun RegistroPantalla(vm: AuthViewModel, alVolver: () -> Unit, alEntrar: () -> Unit) {
    val e = vm.erroresCampo
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        BarraSuperior("Crear cuenta", alVolver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            vm.error?.let { CajaError(it) }
            CampoTexto(vm.nombre, { vm.nombre = it }, "Nombre", e["nombre"])
            CampoTexto(vm.apellidos, { vm.apellidos = it }, "Apellidos", e["apellidos"])
            CampoTexto(vm.email, { vm.email = it }, "Email", e["email"], teclado = KeyboardType.Email)
            CampoTexto(vm.telefono, { vm.telefono = it }, "Teléfono (opcional)", e["telefono"], teclado = KeyboardType.Phone)
            CampoTexto(vm.password, { vm.password = it }, "Contraseña", e["password"] ?: "Mínimo 8 caracteres, con letras y números"
                .takeIf { vm.password.isNotEmpty() && vm.password.length < 8 }, contrasena = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(vm.aceptaPrivacidad, { vm.aceptaPrivacidad = it })
                Text("Acepto la política de privacidad", style = MaterialTheme.typography.bodyMedium)
            }
            e["aceptaPrivacidad"]?.let { Text(it, color = Bh.Rojo, style = MaterialTheme.typography.bodySmall) }
        }
        Column(Modifier.padding(20.dp)) {
            BotonPrimario("Crear cuenta", { vm.registrar(alEntrar) }, cargando = vm.cargando)
        }
    }
}
