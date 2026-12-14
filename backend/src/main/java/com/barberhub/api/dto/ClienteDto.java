package com.barberhub.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

/** Clientes (para recepción). */
public final class ClienteDto {
    private ClienteDto() {
    }

    public record Cliente(Integer id, String nombre, String apellidos, String email, String telefono,
                          String avatarUrl, String rol, String estado, OffsetDateTime fechaRegistro) {
    }

    public record ClienteDetalle(Integer id, String nombre, String apellidos, String email, String telefono,
                                 String avatarUrl, String rol, String estado, OffsetDateTime fechaRegistro,
                                 Integer totalReservas) {
    }

    public record NuevoClientePeticion(
            @NotBlank @Size(max = 60) String nombre,
            @NotBlank @Size(max = 100) String apellidos,
            @NotBlank @Pattern(regexp = AuthDto.TELEFONO, message = "Teléfono no válido") String telefono,
            @Email @Size(max = 120) String email) {
    }
}
