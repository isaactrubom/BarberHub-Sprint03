package com.barberhub.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

/** Esquemas de autenticación y usuario (tags Auth y Usuarios). */
public final class AuthDto {
    private AuthDto() {
    }

    public static final String TELEFONO = "^\\+?[0-9 ]{9,19}$";
    /** Mínimo 8 caracteres, con al menos una letra y un número. */
    public static final String PASSWORD = "^(?=.*[A-Za-z])(?=.*[0-9]).{8,72}$";

    public record RegistroPeticion(
            @NotBlank @Size(max = 60) String nombre,
            @NotBlank @Size(max = 100) String apellidos,
            @NotBlank @Email @Size(max = 120) String email,
            @NotBlank @Pattern(regexp = PASSWORD, message = "Mínimo 8 caracteres, con letras y números") String password,
            @Pattern(regexp = TELEFONO, message = "Teléfono no válido") String telefono,
            @NotNull @AssertTrue(message = "Debes aceptar la política de privacidad") Boolean aceptaPrivacidad) {
    }

    public record LoginPeticion(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record AuthRespuesta(String token, String tipo, long expiraEn, Usuario usuario) {
    }

    public record Usuario(Integer id, String nombre, String apellidos, String email, String telefono,
                          String avatarUrl, String rol, String estado, Integer barberiaId,
                          OffsetDateTime fechaRegistro) {
    }

    /** PATCH: solo se cambian los campos que llegan. */
    public record PerfilPeticion(
            @Size(min = 1, max = 60) String nombre,
            @Size(min = 1, max = 100) String apellidos,
            @Email @Size(max = 120) String email,
            @Pattern(regexp = TELEFONO, message = "Teléfono no válido") String telefono) {
    }

    public record CambioPasswordPeticion(
            @NotBlank String passwordActual,
            @NotBlank @Pattern(regexp = PASSWORD, message = "Mínimo 8 caracteres, con letras y números") String passwordNueva,
            @NotBlank String passwordRepetida) {
    }
}
