package com.barberhub.app.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.barberhub.app.ui.tema.Bh

/** Componentes compartidos del sistema de diseño (botones, tarjetas, chips, franjas y estados). */

@Composable
fun BotonPrimario(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true,
                  cargando: Boolean = false) {
    Button(onClick = onClick, enabled = habilitado && !cargando, modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Bh.Azul, disabledContainerColor = Bh.Borde,
            disabledContentColor = Bh.Gris)) {
        if (cargando) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
        else Text(texto, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun BotonSecundario(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Bh.AzulSuave, contentColor = Bh.AzulOscuro)) {
        Text(texto, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun Enlace(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Bh.Carbon) {
    Text(texto, modifier = modifier.clickable(onClick = onClick).padding(8.dp), color = color,
        style = MaterialTheme.typography.labelLarge, textDecoration = TextDecoration.Underline)
}

@Composable
fun Tarjeta(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Bh.Superficie)
        .border(1.dp, Bh.Borde, RoundedCornerShape(16.dp)).padding(16.dp), content = contenido)
}

@Composable
fun BarraSuperior(titulo: String, alVolver: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (alVolver != null) IconButton(onClick = alVolver) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
        } else Spacer(Modifier.width(12.dp))
        Text(titulo, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun FilaDato(etiqueta: String, valor: String, negrita: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(etiqueta, color = Bh.Gris, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
            modifier = Modifier.padding(end = 16.dp))
        Text(valor, style = MaterialTheme.typography.bodyMedium, fontWeight = if (negrita) FontWeight.SemiBold else null,
            textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
    HorizontalDivider(color = Bh.Fondo)
}

@Composable
fun CajaInfo(texto: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Bh.Info).padding(14.dp)) {
        Icon(Icons.Outlined.Info, null, tint = Bh.Gris, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = Bh.Carbon)
    }
}

@Composable
fun CajaError(texto: String, modifier: Modifier = Modifier) {
    Text(texto, modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Bh.RojoSuave).padding(14.dp),
        color = Bh.Rojo, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun ChipEstado(estado: String, yaPaso: Boolean = false) {
    val (fondo, color, texto) = when {
        // Cita pasada que recepción aún no ha marcado como realizada
        estado == "CONFIRMADA" && yaPaso -> Triple(Bh.DoradoSuave, Color(0xFF8A6D3B), "Pendiente de asistencia")
        estado == "CONFIRMADA" -> Triple(Bh.VerdeSuave, Bh.Verde, "Confirmada")
        estado == "REALIZADA" -> Triple(Bh.Info, Color(0xFF3F4A5A), "Realizada")
        estado == "CANCELADA" -> Triple(Bh.RojoSuave, Bh.Rojo, "Cancelada")
        else -> Triple(Bh.Info, Bh.Gris, estado)
    }
    Text("● $texto", Modifier.clip(RoundedCornerShape(50)).background(fondo).padding(horizontal = 10.dp, vertical = 4.dp),
        color = color, style = MaterialTheme.typography.labelMedium)
}

@Composable
fun Avatar(iniciales: String, url: String? = null, tam: Dp = 44.dp) {
    Box(Modifier.size(tam).clip(CircleShape).background(Bh.Dorado), contentAlignment = Alignment.Center) {
        Text(iniciales, fontWeight = FontWeight.Bold, color = Bh.Carbon, fontSize = (tam.value * 0.36f).sp)
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize())
    }
}

/** Indicador de pasos del asistente de reserva. */
@Composable
fun PasosReserva(actual: Int, pasos: List<String> = listOf("Barbero", "Fecha", "Hora", "Confirmar")) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        pasos.forEachIndexed { i, p ->
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (i <= actual) Bh.Carbon else Bh.Borde))
                Text("${i + 1} · $p", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp),
                    fontWeight = if (i == actual) FontWeight.Bold else null, color = if (i <= actual) Bh.Carbon else Bh.Gris)
            }
        }
    }
}

/** Franja horaria (mismo componente y misma regla que la app de recepción). */
@Composable
fun FranjaChip(hora: String, estado: String, seleccionada: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val libre = estado == "LIBRE"
    val forma = RoundedCornerShape(12.dp)
    Column(
        modifier.height(58.dp).clip(forma)
            .background(if (seleccionada) Bh.Azul else if (libre) Bh.Superficie else Bh.Fondo)
            .border(if (seleccionada) BorderStroke(1.5.dp, Bh.Carbon) else BorderStroke(1.dp, Bh.Borde), forma)
            .clickable(enabled = libre, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(hora, fontWeight = FontWeight.SemiBold, color = if (seleccionada) Color.White else if (libre) Bh.Carbon else Bh.GrisClaro,
            textDecoration = if (libre) null else TextDecoration.LineThrough, fontSize = 15.sp)
        if (!libre) Text(when (estado) { "OCUPADA" -> "Ocupada"; "NO_CABE" -> "No cabe"; "PASADA" -> "Pasada"; else -> estado },
            color = Bh.Gris, style = MaterialTheme.typography.labelSmall)
    }
}

/** Contenedor de los 4 estados: cargando, éxito, error (con M60 · sin conexión) y vacío. */
@Composable
fun <T> PantallaEstado(estado: EstadoUi<T>, alReintentar: () -> Unit, modifier: Modifier = Modifier,
                       contenido: @Composable (T) -> Unit) {
    Box(modifier) {
        when (estado) {
            is EstadoUi.Cargando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Bh.Azul)
            }
            is EstadoUi.Exito -> contenido(estado.datos)
            is EstadoUi.Vacio -> MensajeCentral(Icons.Outlined.EventBusy, estado.mensaje, null, null)
            is EstadoUi.Error -> MensajeCentral(
                if (estado.error.sinConexion) Icons.Outlined.WifiOff else Icons.Outlined.ErrorOutline,
                if (estado.error.sinConexion) "Sin conexión" else "Algo ha fallado",
                estado.error.completo(), alReintentar)
        }
    }
}

@Composable
fun MensajeCentral(icono: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, texto: String?,
                   alReintentar: (() -> Unit)?, modifier: Modifier = Modifier, accion: String = "Reintentar") {
    Column(modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(Bh.Info), contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = Bh.Gris, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(titulo, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (texto != null) {
            Spacer(Modifier.height(8.dp))
            Text(texto, color = Bh.Gris, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
        }
        if (alReintentar != null) {
            Spacer(Modifier.height(20.dp))
            BotonPrimario(accion, alReintentar, Modifier.widthIn(max = 260.dp))
        }
    }
}

@Composable
fun CampoTexto(valor: String, alCambiar: (String) -> Unit, etiqueta: String, error: String? = null,
               modifier: Modifier = Modifier, contrasena: Boolean = false,
               teclado: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text) {
    Column(modifier.fillMaxWidth()) {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 6.dp))
        OutlinedTextField(valor, alCambiar, Modifier.fillMaxWidth(), singleLine = true, isError = error != null,
            shape = RoundedCornerShape(12.dp),
            visualTransformation = if (contrasena) androidx.compose.ui.text.input.PasswordVisualTransformation()
            else androidx.compose.ui.text.input.VisualTransformation.None,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = teclado),
            colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Bh.Superficie,
                focusedContainerColor = Bh.Superficie, unfocusedBorderColor = Bh.Borde))
        if (error != null) Text(error, color = Bh.Rojo, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun BannerDemo() {
    Text("MODO DEMO · datos simulados del contrato OpenAPI", Modifier.fillMaxWidth().background(Bh.Dorado)
        .padding(6.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = Bh.Carbon)
}
