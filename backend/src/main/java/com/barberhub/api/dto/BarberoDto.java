package com.barberhub.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

import static com.barberhub.api.dto.ComunDto.HORA;

/** Barberos, su jornada semanal y sus ausencias (Sprint 03). */
public final class BarberoDto {
    private BarberoDto() {
    }

    public record Barbero(Integer id, String nombre, String apellidos, String nombreCompleto, String fotoUrl,
                          String especialidad, Boolean activo) {
    }

    public record BarberoPeticion(
            @NotBlank @Size(max = 60) String nombre,
            @NotBlank @Size(max = 100) String apellidos,
            @Size(max = 100) String especialidad,
            Boolean activo) {
    }

    public record JornadaDia(
            @NotNull @Pattern(regexp = BarberiaDto.DIA) String dia,
            @NotNull Boolean trabaja,
            @Pattern(regexp = HORA) String horaInicio,
            @Pattern(regexp = HORA) String horaFin) {
    }

    public record JornadaSemanal(Integer barberoId, List<JornadaDia> dias) {
    }

    public record JornadaSemanalPeticion(@NotNull @Size(min = 7, max = 7) List<@Valid JornadaDia> dias) {
    }

    public record Ausencia(Integer id, Integer barberoId, LocalDate fechaInicio, LocalDate fechaFin, String motivo) {
    }

    public record AusenciaPeticion(@NotNull LocalDate fechaInicio, @NotNull LocalDate fechaFin,
                                   @NotBlank @Size(max = 100) String motivo) {
    }
}
