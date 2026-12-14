package com.barberhub.api.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Esquemas comunes del contrato: Error, Mensaje y EstadoPeticion. */
public final class ComunDto {
    private ComunDto() {
    }

    /** Patrón de hora HH:MM usado en todo el contrato. */
    public static final String HORA = "^([01][0-9]|2[0-3]):[0-5][0-9]$";

    public record ErrorRespuesta(ErrorCuerpo error) {
    }

    public record ErrorCuerpo(String codigo, String mensaje, List<DetalleError> detalles) {
    }

    public record DetalleError(String campo, String mensaje) {
    }

    public record Mensaje(String mensaje) {
    }

    /** Activar o desactivar un servicio o un barbero. */
    public record EstadoPeticion(@NotNull Boolean activo) {
    }
}
