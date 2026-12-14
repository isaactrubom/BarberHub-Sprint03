package com.barberhub.api.web;

import com.barberhub.api.dto.AgendaDto.Agenda;
import com.barberhub.api.dto.ClienteDto.Cliente;
import com.barberhub.api.dto.ClienteDto.ClienteDetalle;
import com.barberhub.api.dto.ClienteDto.NuevoClientePeticion;
import com.barberhub.api.dto.DisponibilidadDto.Disponibilidad;
import com.barberhub.api.dto.DisponibilidadDto.DisponibilidadBarberos;
import com.barberhub.api.dto.ReservaDto.GestionReservaPeticion;
import com.barberhub.api.dto.ReservaDto.ListaReservas;
import com.barberhub.api.dto.ReservaDto.ReasignacionPeticion;
import com.barberhub.api.dto.ReservaDto.Reserva;
import com.barberhub.api.dto.ReservaDto.ReservaPeticion;
import com.barberhub.api.repositorio.ReservaRepositorio.Filtros;
import com.barberhub.api.seguridad.UsuarioActual;
import com.barberhub.api.servicio.AgendaService;
import com.barberhub.api.servicio.ClienteService;
import com.barberhub.api.servicio.DisponibilidadService;
import com.barberhub.api.servicio.ReservaService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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

/** Tags Disponibilidad, Reservas, Agenda y Clientes del contrato. */
@RestController
public class ReservaController {

    private final DisponibilidadService disponibilidad;
    private final ReservaService reservas;
    private final AgendaService agenda;
    private final ClienteService clientes;

    public ReservaController(DisponibilidadService disponibilidad, ReservaService reservas, AgendaService agenda,
                             ClienteService clientes) {
        this.disponibilidad = disponibilidad;
        this.reservas = reservas;
        this.agenda = agenda;
        this.clientes = clientes;
    }

    // ---- Disponibilidad ----------------------------------------------------
    @GetMapping("/disponibilidad")
    public Disponibilidad disponibilidad(UsuarioActual u, @RequestParam int servicioId, @RequestParam int barberoId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return disponibilidad.deBarbero(u, servicioId, barberoId, fecha);
    }

    @GetMapping("/disponibilidad/barberos")
    public DisponibilidadBarberos barberos(UsuarioActual u, @RequestParam int servicioId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return disponibilidad.barberos(u, servicioId, fecha);
    }

    // ---- Reservas --------------------------------------------------------
    @PostMapping("/reservas")
    @ResponseStatus(HttpStatus.CREATED)
    public Reserva crear(UsuarioActual u, @Valid @RequestBody ReservaPeticion p) {
        return reservas.crear(u, p);
    }

    @GetMapping("/reservas")
    public ListaReservas listar(UsuarioActual u,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Integer clienteId,
            @RequestParam(required = false) Integer barberoId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @Pattern(regexp = "CONFIRMADA|REALIZADA|CANCELADA") String estado,
            @RequestParam(required = false) String codigo,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limite,
            @RequestParam(defaultValue = "0") @Min(0) int desplazamiento) {
        return reservas.listar(u, new Filtros(fecha, desde, hasta, clienteId, barberoId, q, estado, codigo, limite,
                desplazamiento));
    }

    @GetMapping("/reservas/{id}")
    public Reserva buscar(UsuarioActual u, @PathVariable int id) {
        return reservas.buscar(u, id);
    }

    @PatchMapping("/reservas/{id}")
    public Reserva gestionar(UsuarioActual u, @PathVariable int id, @Valid @RequestBody GestionReservaPeticion p) {
        return reservas.gestionar(u, id, p);
    }

    @PostMapping("/reservas/{id}/cancelar")
    public Reserva cancelar(UsuarioActual u, @PathVariable int id) {
        return reservas.cancelar(u, id);
    }

    @PutMapping("/reservas/{id}/reasignar")
    public Reserva reasignar(UsuarioActual u, @PathVariable int id, @Valid @RequestBody ReasignacionPeticion p) {
        return reservas.reasignar(u, id, p);
    }

    @GetMapping("/usuarios/me/reservas")
    public ListaReservas misReservas(UsuarioActual u,
            @RequestParam(defaultValue = "proximas") @Pattern(regexp = "proximas|historial") String tipo,
            @RequestParam(defaultValue = "20") @Min(1) @Max(200) int limite,
            @RequestParam(defaultValue = "0") @Min(0) int desplazamiento) {
        return reservas.deCliente(u, tipo, limite, desplazamiento);
    }

    // ---- Agenda y clientes (recepción) ---------------------------------------
    @GetMapping("/agenda")
    public Agenda agenda(UsuarioActual u,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return agenda.agenda(u, fecha);
    }

    @GetMapping("/clientes")
    public List<Cliente> clientes(@RequestParam(defaultValue = "") String q) {
        return clientes.buscar(q);
    }

    @PostMapping("/clientes")
    @ResponseStatus(HttpStatus.CREATED)
    public Cliente crearCliente(@Valid @RequestBody NuevoClientePeticion p) {
        return clientes.crear(p);
    }

    @GetMapping("/clientes/{id}")
    public ClienteDetalle cliente(@PathVariable int id) {
        return clientes.detalle(id);
    }
}
