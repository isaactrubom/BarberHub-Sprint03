package com.barberhub.api.servicio;

import com.barberhub.api.dto.AuthDto.AuthRespuesta;
import com.barberhub.api.dto.AuthDto.CambioPasswordPeticion;
import com.barberhub.api.dto.AuthDto.LoginPeticion;
import com.barberhub.api.dto.AuthDto.PerfilPeticion;
import com.barberhub.api.dto.AuthDto.RegistroPeticion;
import com.barberhub.api.dto.AuthDto.Usuario;
import com.barberhub.api.dto.ComunDto.DetalleError;
import com.barberhub.api.error.ApiException;
import com.barberhub.api.repositorio.UsuarioRepositorio;
import com.barberhub.api.seguridad.TokenService;
import com.barberhub.api.seguridad.UsuarioActual;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Registro, login y gestión del propio perfil. */
@Service
public class AuthService {

    private final UsuarioRepositorio usuarios;
    private final PasswordEncoder passwords;
    private final TokenService tokens;
    private final AlmacenImagenes imagenes;

    public AuthService(UsuarioRepositorio usuarios, PasswordEncoder passwords, TokenService tokens,
                       AlmacenImagenes imagenes) {
        this.usuarios = usuarios;
        this.passwords = passwords;
        this.tokens = tokens;
        this.imagenes = imagenes;
    }

    public AuthRespuesta registrar(RegistroPeticion p) {
        String email = p.email().trim().toLowerCase();
        if (usuarios.existeEmail(email, null)) {
            throw ApiException.conflicto("EMAIL_DUPLICADO", "Ya existe una cuenta con ese email");
        }
        int id = usuarios.insertarCliente(p.nombre().trim(), p.apellidos().trim(), email,
                passwords.encode(p.password()), vacioANull(p.telefono()), "ACTIVA");
        Usuario u = usuarios.buscar(id).orElseThrow();
        return respuesta(u);
    }

    public AuthRespuesta login(LoginPeticion p) {
        var cred = usuarios.credenciales(p.email().trim().toLowerCase())
                .filter(c -> c.passwordHash() != null && passwords.matches(p.password(), c.passwordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "CREDENCIALES_INCORRECTAS",
                        "Email o contraseña incorrectos"));
        if ("BLOQUEADA".equals(cred.estado())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CUENTA_BLOQUEADA",
                    "Tu cuenta está bloqueada. Contacta con la barbería.");
        }
        return respuesta(usuarios.buscar(cred.id()).orElseThrow());
    }

    public Usuario yo(UsuarioActual actual) {
        return usuarios.buscar(actual.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_NO_VALIDO", "El usuario ya no existe"));
    }

    public Usuario actualizarPerfil(UsuarioActual actual, PerfilPeticion p) {
        Usuario u = yo(actual);
        String email = p.email() == null ? u.email() : p.email().trim().toLowerCase();
        if (p.email() != null && usuarios.existeEmail(email, u.id())) {
            throw ApiException.conflicto("EMAIL_DUPLICADO", "Ya existe una cuenta con ese email");
        }
        usuarios.actualizarPerfil(u.id(),
                p.nombre() == null ? u.nombre() : p.nombre().trim(),
                p.apellidos() == null ? u.apellidos() : p.apellidos().trim(),
                email,
                p.telefono() == null ? u.telefono() : vacioANull(p.telefono()));
        return yo(actual);
    }

    public void cambiarPassword(UsuarioActual actual, CambioPasswordPeticion p) {
        String hash = usuarios.hashPassword(actual.id()).orElse(null);
        if (hash == null || !passwords.matches(p.passwordActual(), hash)) {
            throw ApiException.datosNoValidos("La contraseña actual no es correcta",
                    List.of(new DetalleError("passwordActual", "No coincide con tu contraseña actual")));
        }
        if (!p.passwordNueva().equals(p.passwordRepetida())) {
            throw ApiException.datosNoValidos("Las contraseñas no coinciden",
                    List.of(new DetalleError("passwordRepetida", "Debe ser igual a la nueva contraseña")));
        }
        usuarios.actualizarPassword(actual.id(), passwords.encode(p.passwordNueva()));
    }

    public Usuario cambiarAvatar(UsuarioActual actual, MultipartFile archivo) {
        usuarios.actualizarAvatar(actual.id(), imagenes.guardar("avatars", actual.id(), archivo));
        return yo(actual);
    }

    public Usuario quitarAvatar(UsuarioActual actual) {
        usuarios.actualizarAvatar(actual.id(), null);
        return yo(actual);
    }

    private AuthRespuesta respuesta(Usuario u) {
        return new AuthRespuesta(tokens.emitir(u.id(), u.rol(), u.barberiaId()), "Bearer", tokens.segundosValidez(), u);
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
