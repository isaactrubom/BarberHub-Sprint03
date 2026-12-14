package com.barberhub.api.web;

import com.barberhub.api.dto.BarberoDto.Ausencia;
import com.barberhub.api.dto.BarberoDto.AusenciaPeticion;
import com.barberhub.api.dto.BarberoDto.Barbero;
import com.barberhub.api.dto.BarberoDto.BarberoPeticion;
import com.barberhub.api.dto.BarberoDto.JornadaSemanal;
import com.barberhub.api.dto.BarberoDto.JornadaSemanalPeticion;
import com.barberhub.api.dto.ComunDto.EstadoPeticion;
import com.barberhub.api.seguridad.UsuarioActual;
import com.barberhub.api.servicio.BarberoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Tag Barberos del contrato (Sprint 03). */
@RestController
public class BarberoController {

    private final BarberoService barberos;

    public BarberoController(BarberoService barberos) {
        this.barberos = barberos;
    }

    @GetMapping("/barberos")
    public List<Barbero> listar(UsuarioActual u, @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return barberos.listar(u, incluirInactivos);
    }

    @GetMapping("/barberos/{id}")
    public Barbero buscar(@PathVariable int id) {
        return barberos.buscar(id);
    }

    @PostMapping("/barberos")
    @ResponseStatus(HttpStatus.CREATED)
    public Barbero crear(UsuarioActual u, @Valid @RequestBody BarberoPeticion p) {
        return barberos.crear(u, p);
    }

    @PutMapping("/barberos/{id}")
    public Barbero modificar(UsuarioActual u, @PathVariable int id, @Valid @RequestBody BarberoPeticion p) {
        return barberos.modificar(u, id, p);
    }

    @PatchMapping("/barberos/{id}/estado")
    public Barbero estado(UsuarioActual u, @PathVariable int id, @Valid @RequestBody EstadoPeticion p) {
        return barberos.cambiarEstado(u, id, p.activo());
    }

    @PutMapping(path = "/barberos/{id}/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Barbero foto(UsuarioActual u, @PathVariable int id, @RequestPart("archivo") MultipartFile archivo) {
        return barberos.cambiarFoto(u, id, archivo);
    }

    @GetMapping("/barberos/{id}/horario")
    public JornadaSemanal jornada(@PathVariable int id) {
        return barberos.jornada(id);
    }

    @PutMapping("/barberos/{id}/horario")
    public JornadaSemanal cambiarJornada(UsuarioActual u, @PathVariable int id,
                                         @Valid @RequestBody JornadaSemanalPeticion p) {
        return barberos.cambiarJornada(u, id, p.dias());
    }

    @GetMapping("/barberos/{id}/ausencias")
    public List<Ausencia> ausencias(UsuarioActual u, @PathVariable int id) {
        return barberos.ausencias(u, id);
    }

    @PostMapping("/barberos/{id}/ausencias")
    @ResponseStatus(HttpStatus.CREATED)
    public Ausencia crearAusencia(UsuarioActual u, @PathVariable int id, @Valid @RequestBody AusenciaPeticion p) {
        return barberos.crearAusencia(u, id, p);
    }

    @DeleteMapping("/barberos/{id}/ausencias/{idAusencia}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarAusencia(UsuarioActual u, @PathVariable int id, @PathVariable int idAusencia) {
        barberos.borrarAusencia(u, id, idAusencia);
    }
}
