package com.barberhub.api.web;

import com.barberhub.api.dto.AuthDto.AuthRespuesta;
import com.barberhub.api.dto.AuthDto.CambioPasswordPeticion;
import com.barberhub.api.dto.AuthDto.LoginPeticion;
import com.barberhub.api.dto.AuthDto.PerfilPeticion;
import com.barberhub.api.dto.AuthDto.RegistroPeticion;
import com.barberhub.api.dto.AuthDto.Usuario;
import com.barberhub.api.dto.ComunDto.Mensaje;
import com.barberhub.api.seguridad.UsuarioActual;
import com.barberhub.api.servicio.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Tags Auth y Usuarios del contrato. */
@RestController
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/auth/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthRespuesta registro(@Valid @RequestBody RegistroPeticion p) {
        return auth.registrar(p);
    }

    @PostMapping("/auth/login")
    public AuthRespuesta login(@Valid @RequestBody LoginPeticion p) {
        return auth.login(p);
    }

    @GetMapping("/usuarios/me")
    public Usuario yo(UsuarioActual u) {
        return auth.yo(u);
    }

    @PatchMapping("/usuarios/me")
    public Usuario perfil(UsuarioActual u, @Valid @RequestBody PerfilPeticion p) {
        return auth.actualizarPerfil(u, p);
    }

    @PutMapping("/usuarios/me/password")
    public Mensaje password(UsuarioActual u, @Valid @RequestBody CambioPasswordPeticion p) {
        auth.cambiarPassword(u, p);
        return new Mensaje("Contraseña actualizada");
    }

    @PutMapping(path = "/usuarios/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Usuario avatar(UsuarioActual u, @RequestPart("archivo") MultipartFile archivo) {
        return auth.cambiarAvatar(u, archivo);
    }

    @DeleteMapping("/usuarios/me/avatar")
    public Usuario quitarAvatar(UsuarioActual u) {
        return auth.quitarAvatar(u);
    }
}
