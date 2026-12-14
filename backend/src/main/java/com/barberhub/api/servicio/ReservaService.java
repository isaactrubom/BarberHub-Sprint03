package com.barberhub.api.servicio;

import com.barberhub.api.dto.ComunDto.DetalleError;
import com.barberhub.api.dto.ReservaDto.GestionReservaPeticion;
import com.barberhub.api.dto.ReservaDto.ListaReservas;
import com.barberhub.api.dto.ReservaDto.ReasignacionPeticion;
import com.barberhub.api.dto.ReservaDto.Reserva;
import com.barberhub.api.dto.ReservaDto.ReservaPeticion;
import com.barberhub.api.error.ApiException;
import com.barberhub.api.error.CodigosError;
import com.barberhub.api.repositorio.Formatos;
import com.barberhub.api.repositorio.ReservaRepositorio;
import com.barberhub.api.repositorio.ReservaRepositorio.Filtros;
import com.barberhub.api.seguridad.UsuarioActual;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Supplier;

/** Reservas: crear, consultar, cancelar, marcar como realizada y reasignar. */
@Service
public class ReservaService {

    private static final DateTimeFormatter DD_MM = DateTimeFormatter.ofPattern("dd/MM");
    private final ReservaRepositorio repo;
    private final CatalogoService catalogo;
    private final Reloj reloj;

    public ReservaService(ReservaRepositorio repo, CatalogoService catalogo, Reloj reloj) {
        this.repo = repo;
        this.catalogo = catalogo;
        this.reloj = reloj;
    }

    public Reserva crear(UsuarioActual actual, ReservaPeticion p) {
        int idCliente;
        String origen;
        if (actual.esCliente()) {
            if (p.clienteId() != null || p.origen() != null) {
                throw ApiException.datosNoValidos("Un cliente solo puede reservar para sí mismo desde la app",
                        List.of(new DetalleError(p.clienteId() != null ? "clienteId" : "origen", "No permitido")));
            }
            idCliente = actual.id();
            origen = "APP";
        } else {
            if (p.clienteId() == null || p.origen() == null) {
                throw ApiException.datosNoValidos("Indica el cliente y el origen (TELEFONO o PRESENCIAL)",
                        List.of(new DetalleError(p.clienteId() == null ? "clienteId" : "origen", "Obligatorio")));
            }
            idCliente = p.clienteId();
            origen = p.origen();
        }
        LocalTime hora = Formatos.parseHora(p.horaInicio());
        return conReintento(() -> repo.crear(idCliente, p.servicioId(), p.barberoId(), p.fecha(), hora, origen,
                actual.id(), vacioANull(p.observaciones()), reloj.ahora()), actual, p.barberoId(), p.fecha(), hora,
                p.servicioId(), null);
    }

    public Reserva buscar(UsuarioActual actual, int id) {
        Reserva r = repo.buscar(id).orElseThrow(() -> ApiException.noEncontrado("RESERVA_NO_ENCONTRADA",
                "La reserva no existe"));
        comprobarAcceso(actual, id);
        return r;
    }

    public Reserva cancelar(UsuarioActual actual, int id) {
        return repo.cancelar(id, actual.id(), reloj.ahora());
    }

    public Reserva gestionar(UsuarioActual actual, int id, GestionReservaPeticion p) {
        Reserva r = buscar(actual, id);
        boolean realizar = "REALIZADA".equals(p.estado());
        if (realizar) {
            if (!"CONFIRMADA".equals(r.estado())) {
                throw ApiException.conflicto("ESTADO_NO_VALIDO", "Solo se puede marcar como realizada una reserva confirmada");
            }
            if (r.fecha().atTime(Formatos.parseHora(r.horaInicio())).isAfter(reloj.ahora())) {
                throw ApiException.conflicto("ESTADO_NO_VALIDO", "La reserva todavía no ha empezado");
            }
        }
        repo.gestionar(id, realizar, vacioANull(p.observaciones()), p.observaciones() != null);
        return buscar(actual, id);
    }

    public Reserva reasignar(UsuarioActual actual, int id, ReasignacionPeticion p) {
        Reserva actualR = buscar(actual, id);
        LocalTime hora = Formatos.parseHora(p.horaInicio());
        return conReintento(() -> repo.reasignar(id, p.barberoId(), p.fecha(), hora, actual.id(), reloj.ahora()),
                actual, p.barberoId(), p.fecha(), hora, null, actualR);
    }

    public ListaReservas listar(UsuarioActual actual, Filtros f) {
        int b = catalogo.barberiaDe(actual);
        return new ListaReservas(repo.contar(b, f), f.limite(), f.desplazamiento(), repo.listar(b, f));
    }

    public ListaReservas deCliente(UsuarioActual actual, String tipo, int limite, int desplazamiento) {
        boolean proximas = !"historial".equals(tipo);
        return new ListaReservas(repo.contarDeCliente(actual.id(), proximas, reloj.ahora()), limite, desplazamiento,
                repo.deCliente(actual.id(), proximas, reloj.ahora(), limite, desplazamiento));
    }

    private void comprobarAcceso(UsuarioActual actual, int id) {
        var prop = repo.propiedad(id).orElseThrow();
        boolean ok = actual.esCliente() ? prop.idCliente() == actual.id()
                : prop.idBarberia() == catalogo.barberiaDe(actual);
        if (!ok) throw ApiException.sinPermiso("No puedes ver esta reserva");
    }

    /**
     * Ejecuta la operación con un reintento si la BD aborta la transacción por bloqueo, y si la franja
     * está ocupada añade en "detalles" con qué reserva choca (recepción ve el cliente; la app, solo la hora).
     */
    private Reserva conReintento(Supplier<Reserva> op, UsuarioActual actual, int barberoId, LocalDate fecha,
                                 LocalTime inicio, Integer servicioId, Reserva excluir) {
        for (int intento = 1; ; intento++) {
            try {
                return op.get();
            } catch (PessimisticLockingFailureException e) {
                if (intento >= 3) throw e;
            } catch (DataAccessException e) {
                ApiException api = CodigosError.desdeBaseDeDatos(e).orElseThrow(() -> e);
                if (!"FRANJA_OCUPADA".equals(api.codigo())) throw api;
                int minutos = excluir != null ? excluir.servicio().duracionMin()
                        : catalogo.servicio(servicioId).duracionMin();
                throw repo.solapada(barberoId, fecha, inicio, inicio.plusMinutes(minutos),
                                excluir == null ? null : excluir.id())
                        .map(r -> api.conDetalles(List.of(new DetalleError("horaInicio",
                                "Ocupada de " + r.horaInicio() + " a " + r.horaFin() + " (" + r.fecha().format(DD_MM)
                                        + ", " + r.barbero().nombreCompleto()
                                        + (actual.esRecepcion() ? ", " + r.cliente().nombreCompleto() + ", "
                                        + r.codigo() : "") + ")"))))
                        .orElse(api);
            }
        }
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static ApiException limiteNoValido() {
        return new ApiException(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS", "limite debe estar entre 1 y 200");
    }
}
