package com.barberhub.api.servicio;

import com.barberhub.api.config.BarberHubProperties;
import com.barberhub.api.dto.BarberiaDto.Barberia;
import com.barberhub.api.dto.BarberiaDto.DiaEspecial;
import com.barberhub.api.dto.BarberiaDto.DiaEspecialPeticion;
import com.barberhub.api.dto.BarberiaDto.DiaHorario;
import com.barberhub.api.dto.ComunDto.DetalleError;
import com.barberhub.api.dto.ReservaDto.Reserva;
import com.barberhub.api.dto.ServicioDto.Servicio;
import com.barberhub.api.dto.ServicioDto.ServicioPeticion;
import com.barberhub.api.error.ApiException;
import com.barberhub.api.repositorio.CatalogoRepositorio;
import com.barberhub.api.repositorio.Formatos;
import com.barberhub.api.repositorio.ReservaRepositorio;
import com.barberhub.api.seguridad.UsuarioActual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Barbería (horario y días especiales) y catálogo de servicios. */
@Service
public class CatalogoService {

    private final CatalogoRepositorio repo;
    private final ReservaRepositorio reservas;
    private final BarberHubProperties props;
    private final Reloj reloj;

    public CatalogoService(CatalogoRepositorio repo, ReservaRepositorio reservas, BarberHubProperties props,
                           Reloj reloj) {
        this.repo = repo;
        this.reservas = reservas;
        this.props = props;
        this.reloj = reloj;
    }

    /** Barbería con la que trabaja quien llama: la suya si es recepción; la de la app si no. */
    public int barberiaDe(UsuarioActual actual) {
        return actual != null && actual.esRecepcion() && actual.barberiaId() != null
                ? actual.barberiaId() : props.barberiaPorDefecto();
    }

    // ---- Barbería -------------------------------------------------------
    public Barberia barberia(UsuarioActual actual) {
        return repo.barberia(barberiaDe(actual))
                .orElseThrow(() -> ApiException.noEncontrado("RECURSO_NO_ENCONTRADO", "La barbería no existe"));
    }

    @Transactional
    public Barberia cambiarHorario(UsuarioActual actual, List<DiaHorario> dias) {
        int b = barberiaDe(actual);
        validarSemana(dias.stream().map(DiaHorario::dia).toList());
        List<DetalleError> errores = new ArrayList<>();
        for (DiaHorario d : dias) {
            if (Boolean.TRUE.equals(d.abierto())) validarRango(d.dia(), d.horaApertura(), d.horaCierre(), errores);
        }
        if (!errores.isEmpty()) throw ApiException.datosNoValidos("Revisa el horario", errores);
        // Reservas futuras que quedarían fuera del nuevo horario semanal (los días especiales mandan sobre él)
        List<Reserva> afectadas = new ArrayList<>();
        for (Reserva r : reservasFuturas(b)) {
            if (repo.existeDiaEspecial(b, r.fecha())) continue;
            DiaHorario d = dias.get(r.fecha().getDayOfWeek().getValue() - 1);
            if (!Boolean.TRUE.equals(d.abierto()) || fueraDe(r, d.horaApertura(), d.horaCierre())) afectadas.add(r);
        }
        Conflictos.siHay(afectadas, "El nuevo horario deja reservas fuera");
        repo.reemplazarHorario(b, dias);
        return barberia(actual);
    }

    public List<DiaEspecial> diasEspeciales(UsuarioActual actual, LocalDate desde, LocalDate hasta) {
        LocalDate d = desde != null ? desde : reloj.hoy();
        LocalDate h = hasta != null ? hasta : d.plusYears(1);
        return repo.diasEspeciales(barberiaDe(actual), d, h);
    }

    public DiaEspecial crearDiaEspecial(UsuarioActual actual, DiaEspecialPeticion p) {
        int b = barberiaDe(actual);
        if (p.fecha().isBefore(reloj.hoy())) {
            throw ApiException.datosNoValidos("La fecha ya ha pasado",
                    List.of(new DetalleError("fecha", "Debe ser hoy o posterior")));
        }
        LocalTime ap = null, ci = null;
        if (!p.cerrado()) {
            List<DetalleError> errores = new ArrayList<>();
            validarRango("horario", p.horaApertura(), p.horaCierre(), errores);
            if (!errores.isEmpty()) throw ApiException.datosNoValidos("Indica el horario especial", errores);
            ap = Formatos.parseHora(p.horaApertura());
            ci = Formatos.parseHora(p.horaCierre());
        }
        if (repo.existeDiaEspecial(b, p.fecha())) {
            throw ApiException.conflicto("DIA_ESPECIAL_DUPLICADO", "Ya hay un día especial en esa fecha");
        }
        List<Reserva> afectadas = reservas.futurasDeBarberia(b, p.fecha(), reloj.ahora()).stream()
                .filter(r -> p.cerrado() || fueraDe(r, p.horaApertura(), p.horaCierre())).toList();
        Conflictos.siHay(afectadas, p.cerrado() ? "Ese día hay reservas confirmadas"
                : "El horario especial deja reservas fuera");
        int id = repo.insertarDiaEspecial(b, p.fecha(), p.cerrado(), ap, ci, p.descripcion().trim());
        return repo.diaEspecial(b, id).orElseThrow();
    }

    public void borrarDiaEspecial(UsuarioActual actual, int id) {
        int b = barberiaDe(actual);
        repo.diaEspecial(b, id).orElseThrow(() -> ApiException.noEncontrado("RECURSO_NO_ENCONTRADO",
                "El día especial no existe"));
        repo.borrarDiaEspecial(id);
    }

    // ---- Servicios ------------------------------------------------------
    public List<Servicio> servicios(UsuarioActual actual, boolean incluirInactivos) {
        if (incluirInactivos && (actual == null || !actual.esRecepcion())) {
            throw ApiException.sinPermiso("Solo recepción puede ver los servicios desactivados");
        }
        return repo.servicios(barberiaDe(actual), incluirInactivos);
    }

    public Servicio servicio(int id) {
        return repo.servicio(id).orElseThrow(() -> ApiException.noEncontrado("SERVICIO_NO_ENCONTRADO",
                "El servicio no existe"));
    }

    public Servicio crearServicio(UsuarioActual actual, ServicioPeticion p) {
        int b = barberiaDe(actual);
        if (repo.existeNombreServicio(b, p.nombre().trim(), null)) {
            throw ApiException.conflicto("SERVICIO_DUPLICADO", "Ya existe un servicio con ese nombre");
        }
        int id = repo.insertarServicio(b, p.nombre().trim(), p.descripcion().trim(), p.precio(), p.duracionMin(),
                p.activo() == null || p.activo());
        return servicio(id);
    }

    public Servicio modificarServicio(UsuarioActual actual, int id, ServicioPeticion p) {
        Servicio s = servicioPropio(actual, id);
        if (repo.existeNombreServicio(barberiaDe(actual), p.nombre().trim(), id)) {
            throw ApiException.conflicto("SERVICIO_DUPLICADO", "Ya existe un servicio con ese nombre");
        }
        // Las reservas ya hechas guardan su hora de fin y precio: no cambian.
        repo.actualizarServicio(id, p.nombre().trim(), p.descripcion().trim(), p.precio(), p.duracionMin(),
                p.activo() == null ? s.activo() : p.activo());
        return servicio(id);
    }

    public Servicio estadoServicio(UsuarioActual actual, int id, boolean activo) {
        servicioPropio(actual, id);
        repo.estadoServicio(id, activo);
        return servicio(id);
    }

    private Servicio servicioPropio(UsuarioActual actual, int id) {
        Servicio s = servicio(id);
        if (repo.barberiaDeServicio(id).orElse(-1) != barberiaDe(actual)) {
            throw ApiException.sinPermiso("El servicio es de otra barbería");
        }
        return s;
    }

    // ---- Utilidades -----------------------------------------------------
    private List<Reserva> reservasFuturas(int idBarberia) {
        var f = new ReservaRepositorio.Filtros(null, reloj.hoy(), null, null, null, null, "CONFIRMADA", null, 10_000, 0);
        return reservas.listar(idBarberia, f);
    }

    static boolean fueraDe(Reserva r, String inicio, String fin) {
        return r.horaInicio().compareTo(inicio) < 0 || r.horaFin().compareTo(fin) > 0;
    }

    static void validarRango(String campo, String inicio, String fin, List<DetalleError> errores) {
        if (inicio == null || fin == null) {
            errores.add(new DetalleError(campo, "Indica la hora de inicio y la de fin"));
        } else if (fin.compareTo(inicio) <= 0) {
            errores.add(new DetalleError(campo, "La hora de fin debe ser posterior a la de inicio"));
        }
    }

    static void validarSemana(List<String> dias) {
        if (!dias.equals(List.of(Formatos.DIAS))) {
            throw ApiException.datosNoValidos("Envía los 7 días en orden, de LUNES a DOMINGO",
                    List.of(new DetalleError("dias", "Orden LUNES...DOMINGO")));
        }
    }
}
