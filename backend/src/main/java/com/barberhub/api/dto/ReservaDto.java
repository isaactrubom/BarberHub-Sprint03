package com.barberhub.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static com.barberhub.api.dto.ComunDto.HORA;

/** Reservas. */
public final class ReservaDto {
    private ReservaDto() {
    }

    public record Reserva(Integer id, String codigo, LocalDate fecha, String horaInicio, String horaFin,
                          String estado, String origen, BigDecimal precio, String observaciones,
                          ServicioResumen servicio, BarberoResumen barbero, ClienteResumen cliente,
                          CreadorResumen creadaPor, OffsetDateTime fechaCreacion, OffsetDateTime fechaCancelacion) {
    }

    public record ServicioResumen(Integer id, String nombre, Integer duracionMin) {
    }

    public record BarberoResumen(Integer id, String nombreCompleto, String fotoUrl) {
    }

    public record ClienteResumen(Integer id, String nombreCompleto, String email, String telefono) {
    }

    public record CreadorResumen(Integer id, String nombreCompleto, String rol) {
    }

    public record ListaReservas(Integer total, Integer limite, Integer desplazamiento, List<Reserva> reservas) {
    }

    /**
     * CLIENTE: servicioId, barberoId, fecha, horaInicio (origen APP lo pone el servidor).
     * RECEPCION: además clienteId y origen TELEFONO o PRESENCIAL.
     */
    public record ReservaPeticion(
            @NotNull Integer servicioId,
            @NotNull Integer barberoId,
            @NotNull LocalDate fecha,
            @NotNull @Pattern(regexp = HORA, message = "Formato HH:MM") String horaInicio,
            Integer clienteId,
            @Pattern(regexp = "TELEFONO|PRESENCIAL") String origen,
            @Size(max = 255) String observaciones) {
    }

    public record GestionReservaPeticion(@Pattern(regexp = "REALIZADA") String estado,
                                         @Size(max = 255) String observaciones) {
    }

    public record ReasignacionPeticion(
            @NotNull Integer barberoId,
            @NotNull LocalDate fecha,
            @NotNull @Pattern(regexp = HORA, message = "Formato HH:MM") String horaInicio) {
    }
}
