package com.barberhub.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

import static com.barberhub.api.dto.ComunDto.HORA;

/** Barbería, horario semanal y días especiales (festivos y horarios especiales). */
public final class BarberiaDto {
    private BarberiaDto() {
    }

    public static final String DIA = "LUNES|MARTES|MIERCOLES|JUEVES|VIERNES|SABADO|DOMINGO";

    public record Barberia(Integer id, String nombre, String descripcion, String direccion, String telefono,
                           String email, Integer intervaloMin, List<DiaHorario> horario) {
    }

    public record DiaHorario(
            @NotNull @Pattern(regexp = DIA) String dia,
            @NotNull Boolean abierto,
            @Pattern(regexp = HORA) String horaApertura,
            @Pattern(regexp = HORA) String horaCierre) {
    }

    public record HorarioSemanalPeticion(@NotNull @Size(min = 7, max = 7) List<@Valid DiaHorario> dias) {
    }

    public record DiaEspecial(Integer id, LocalDate fecha, Boolean cerrado, String horaApertura,
                              String horaCierre, String descripcion) {
    }

    public record DiaEspecialPeticion(
            @NotNull LocalDate fecha,
            @NotNull Boolean cerrado,
            @Pattern(regexp = HORA) String horaApertura,
            @Pattern(regexp = HORA) String horaCierre,
            @NotBlank @Size(max = 100) String descripcion) {
    }
}
