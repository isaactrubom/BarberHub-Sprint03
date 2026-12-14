package com.barberhub.api.dto;

import java.time.LocalDate;
import java.util.List;

/** Disponibilidad calculada por barbero (procedimiento sp_disponibilidad). */
public final class DisponibilidadDto {
    private DisponibilidadDto() {
    }

    /** estado: LIBRE, OCUPADA, NO_CABE o PASADA. */
    public record Franja(String horaInicio, String horaFin, String estado) {
    }

    /**
     * motivo (si el barbero no atiende ese día): CERRADO, FESTIVO, NO_TRABAJA o AUSENCIA.
     * horaInicio/horaFin: jornada del barbero ese día (intersección con el horario de la barbería).
     */
    public record Disponibilidad(Integer servicioId, String servicio, Integer duracionMin, Integer barberoId,
                                 String barbero, LocalDate fecha, Boolean abierto, Boolean trabaja, String motivo,
                                 String horaApertura, String horaCierre, String horaInicio, String horaFin,
                                 Integer intervaloMin, List<Franja> franjas) {
    }

    public record BarberoDisponible(BarberoDto.Barbero barbero, Boolean trabaja, String motivo,
                                    Integer franjasLibres, String primeraLibre) {
    }

    public record DisponibilidadBarberos(Integer servicioId, LocalDate fecha, List<BarberoDisponible> barberos) {
    }
}
