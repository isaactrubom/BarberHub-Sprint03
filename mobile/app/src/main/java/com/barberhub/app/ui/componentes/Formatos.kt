package com.barberhub.app.ui.componentes

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Textos de fecha y precio como en el prototipo ("Hoy, jueves 12 nov 2026", "18 €"). */
object Formatos {
    val ES: Locale = Locale.forLanguageTag("es-ES")

    fun fechaLarga(iso: String, hoy: LocalDate = LocalDate.now()): String {
        val f = LocalDate.parse(iso)
        val dia = f.dayOfWeek.getDisplayName(TextStyle.FULL, ES)
        val mes = f.month.getDisplayName(TextStyle.SHORT, ES).trimEnd('.')
        val base = "$dia ${f.dayOfMonth} $mes ${f.year}"
        return when (f) {
            hoy -> "Hoy, $base"
            hoy.plusDays(1) -> "Mañana, $base"
            else -> base.replaceFirstChar { it.titlecase(ES) }
        }
    }

    /** true si la cita ya ha terminado (para no mostrar "Confirmada" en una cita pasada). */
    fun yaPaso(fecha: String, horaFin: String): Boolean =
        java.time.LocalDateTime.of(LocalDate.parse(fecha), java.time.LocalTime.parse(horaFin)).isBefore(java.time.LocalDateTime.now())

    /** true si la cita aún no ha empezado: misma regla que sp_cancelar_reserva (si no, 409 RESERVA_PASADA). */
    fun sePuedeCancelar(estado: String, fecha: String, horaInicio: String): Boolean =
        estado == "CONFIRMADA" &&
            java.time.LocalDateTime.of(LocalDate.parse(fecha), java.time.LocalTime.parse(horaInicio)).isAfter(java.time.LocalDateTime.now())

    fun precio(p: Double) = if (p % 1.0 == 0.0) "${p.toInt()} €" else String.format(ES, "%.2f €", p)

    fun motivo(m: String?) = when (m) {
        "CERRADO" -> "La barbería está cerrada ese día"
        "FESTIVO" -> "Es festivo: la barbería está cerrada"
        "NO_TRABAJA" -> "No trabaja ese día"
        "AUSENCIA" -> "Está de vacaciones o ausente"
        else -> ""
    }
}
