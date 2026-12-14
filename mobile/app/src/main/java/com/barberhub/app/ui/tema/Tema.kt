package com.barberhub.app.ui.tema

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.barberhub.app.R

/** Sistema de diseño del prototipo Figma (Sprint 01): carbón, azul de acción y dorado; Inter + DM Serif Display. */
object Bh {
    val Fondo = Color(0xFFF2F2F7)
    val Superficie = Color.White
    val Carbon = Color(0xFF1C1C1E)
    val Azul = Color(0xFF007AFF)
    val AzulOscuro = Color(0xFF0066D6)
    val AzulSuave = Color(0xFFE8F1FF)
    val Dorado = Color(0xFFC8A96B)
    val DoradoSuave = Color(0xFFF4EEE2)
    val Verde = Color(0xFF1F7A45)
    val VerdeSuave = Color(0xFFE3F3E8)
    val Rojo = Color(0xFFC0392B)
    val RojoSuave = Color(0xFFFDECEC)
    val Gris = Color(0xFF6E6E73)
    val GrisClaro = Color(0xFFA1A1A6)
    val Borde = Color(0xFFE5E5EA)
    val Info = Color(0xFFEEF0F5)
}

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)
val DmSerif = FontFamily(Font(R.font.dm_serif_display, FontWeight.Normal))

private val tipografia = Typography(
    headlineLarge = TextStyle(fontFamily = DmSerif, fontSize = 40.sp),
    headlineMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 26.sp),
    titleLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    titleMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    bodyLarge = TextStyle(fontFamily = Inter, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = Inter, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = Inter, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    labelMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    labelSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
)

@Composable
fun BarberHubTema(contenido: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Bh.Azul, onPrimary = Color.White, secondary = Bh.Dorado, background = Bh.Fondo,
            surface = Bh.Superficie, onSurface = Bh.Carbon, onBackground = Bh.Carbon, error = Bh.Rojo,
            surfaceVariant = Bh.Info, outline = Bh.Borde,
        ),
        typography = tipografia,
        content = contenido,
    )
}
