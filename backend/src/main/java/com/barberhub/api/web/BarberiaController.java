package com.barberhub.api.web;

import com.barberhub.api.dto.BarberiaDto.Barberia;
import com.barberhub.api.dto.BarberiaDto.DiaEspecial;
import com.barberhub.api.dto.BarberiaDto.DiaEspecialPeticion;
import com.barberhub.api.dto.BarberiaDto.HorarioSemanalPeticion;
import com.barberhub.api.dto.ServicioDto.Servicio;
import com.barberhub.api.dto.ServicioDto.ServicioPeticion;
import com.barberhub.api.dto.ComunDto.EstadoPeticion;
import com.barberhub.api.seguridad.UsuarioActual;
import com.barberhub.api.servicio.CatalogoService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Tags Barbería y Servicios del contrato. */
@RestController
public class BarberiaController {

    private final CatalogoService catalogo;

    public BarberiaController(CatalogoService catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping("/barberia")
    public Barberia barberia(UsuarioActual u) {
        return catalogo.barberia(u);
    }

    @PutMapping("/barberia/horario")
    public Barberia horario(UsuarioActual u, @Valid @RequestBody HorarioSemanalPeticion p) {
        return catalogo.cambiarHorario(u, p.dias());
    }

    @GetMapping("/barberia/dias-especiales")
    public List<DiaEspecial> diasEspeciales(UsuarioActual u,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return catalogo.diasEspeciales(u, desde, hasta);
    }

    @PostMapping("/barberia/dias-especiales")
    @ResponseStatus(HttpStatus.CREATED)
    public DiaEspecial crearDiaEspecial(UsuarioActual u, @Valid @RequestBody DiaEspecialPeticion p) {
        return catalogo.crearDiaEspecial(u, p);
    }

    @DeleteMapping("/barberia/dias-especiales/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarDiaEspecial(UsuarioActual u, @PathVariable int id) {
        catalogo.borrarDiaEspecial(u, id);
    }

    @GetMapping("/servicios")
    public List<Servicio> servicios(UsuarioActual u, @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return catalogo.servicios(u, incluirInactivos);
    }

    @GetMapping("/servicios/{id}")
    public Servicio servicio(@PathVariable int id) {
        return catalogo.servicio(id);
    }

    @PostMapping("/servicios")
    @ResponseStatus(HttpStatus.CREATED)
    public Servicio crear(UsuarioActual u, @Valid @RequestBody ServicioPeticion p) {
        return catalogo.crearServicio(u, p);
    }

    @PutMapping("/servicios/{id}")
    public Servicio modificar(UsuarioActual u, @PathVariable int id, @Valid @RequestBody ServicioPeticion p) {
        return catalogo.modificarServicio(u, id, p);
    }

    @PatchMapping("/servicios/{id}/estado")
    public Servicio estado(UsuarioActual u, @PathVariable int id, @Valid @RequestBody EstadoPeticion p) {
        return catalogo.estadoServicio(u, id, p.activo());
    }
}
