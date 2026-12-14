package com.barberhub.api.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Agenda diaria de recepción: una columna por barbero. */
public final class AgendaDto {
    private AgendaDto() {
    }

    public record Agenda(LocalDate fecha, Boolean abierto, String motivo, String horaApertura, String horaCierre,
                         Integer intervaloMin, Resumen resumen, List<ColumnaBarbero> barberos,
                         OffsetDateTime generadaEn) {
    }

    /** total = reservas no canceladas del día. */
    public record Resumen(Integer total, Integer porAtender, Integer realizadas, Integer canceladas) {
    }

    public record ColumnaBarbero(BarberoDto.Barbero barbero, Boolean trabaja, String motivo, String horaInicio,
                                 String horaFin, List<FranjaAgenda> franjas, List<ReservaDto.Reserva> reservas) {
    }

    /** estado: LIBRE, OCUPADA o FUERA_DE_JORNADA. */
    public record FranjaAgenda(String hora, String estado, Integer reservaId) {
    }
}
