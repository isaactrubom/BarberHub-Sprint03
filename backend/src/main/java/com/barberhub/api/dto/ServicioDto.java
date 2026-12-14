package com.barberhub.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Catálogo de servicios. */
public final class ServicioDto {
    private ServicioDto() {
    }

    public record Servicio(Integer id, String nombre, String descripcion, BigDecimal precio,
                           Integer duracionMin, Boolean activo) {
    }

    public record ServicioPeticion(
            @NotBlank @Size(max = 80) String nombre,
            @NotBlank @Size(max = 255) String descripcion,
            @NotNull @DecimalMin("0.00") @DecimalMax("999.99") BigDecimal precio,
            @NotNull @Min(5) @Max(240) Integer duracionMin,
            Boolean activo) {
    }
}
