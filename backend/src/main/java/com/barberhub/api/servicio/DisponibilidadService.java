package com.barberhub.api.servicio;

import com.barberhub.api.dto.BarberoDto.Barbero;
import com.barberhub.api.dto.DisponibilidadDto.BarberoDisponible;
import com.barberhub.api.dto.DisponibilidadDto.Disponibilidad;
import com.barberhub.api.dto.DisponibilidadDto.DisponibilidadBarberos;
import com.barberhub.api.dto.DisponibilidadDto.Franja;
import com.barberhub.api.dto.ServicioDto.Servicio;
import com.barberhub.api.error.ApiException;
import com.barberhub.api.repositorio.BarberoRepositorio;
import com.barberhub.api.repositorio.BarberoRepositorio.JornadaEfectiva;
import com.barberhub.api.repositorio.CatalogoRepositorio;
import com.barberhub.api.repositorio.ReservaRepositorio;
import com.barberhub.api.seguridad.UsuarioActual;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

import static com.barberhub.api.repositorio.Formatos.hora;

/** Disponibilidad por barbero. La regla la calcula siempre sp_disponibilidad (igual para las dos apps). */
@Service
public class DisponibilidadService {

    private final ReservaRepositorio reservas;
    private final BarberoRepositorio barberos;
    private final CatalogoRepositorio catalogoRepo;
    private final CatalogoService catalogo;
    private final BarberoService barberoService;
    private final Reloj reloj;

    public DisponibilidadService(ReservaRepositorio reservas, BarberoRepositorio barberos,
                                 CatalogoRepositorio catalogoRepo, CatalogoService catalogo,
                                 BarberoService barberoService, Reloj reloj) {
        this.reservas = reservas;
        this.barberos = barberos;
        this.catalogoRepo = catalogoRepo;
        this.catalogo = catalogo;
        this.barberoService = barberoService;
        this.reloj = reloj;
    }

    public Disponibilidad deBarbero(UsuarioActual actual, int servicioId, int barberoId, LocalDate fecha) {
        LocalDate dia = fecha != null ? fecha : reloj.hoy();
        Servicio s = servicioVisible(actual, servicioId);
        List<Franja> franjas = reservas.disponibilidad(servicioId, barberoId, dia, reloj.ahora());
        Barbero b = barberoService.buscar(barberoId);
        JornadaEfectiva j = barberos.jornadaEfectiva(barberoId, dia);
        int barberia = catalogoRepo.barberiaDeServicio(servicioId).orElseThrow();
        return new Disponibilidad(s.id(), s.nombre(), s.duracionMin(), b.id(), b.nombreCompleto(), dia,
                j.barberiaAbierta(), j.trabaja(), j.motivo(), hora(j.apertura()), hora(j.cierre()),
                hora(j.inicio()), hora(j.fin()), catalogoRepo.intervalo(barberia), franjas);
    }

    /** Barberos activos con cuántas franjas libres tienen ese día para el servicio (paso "elige barbero"). */
    public DisponibilidadBarberos barberos(UsuarioActual actual, int servicioId, LocalDate fecha) {
        LocalDate dia = fecha != null ? fecha : reloj.hoy();
        Servicio s = servicioVisible(actual, servicioId);
        if (!s.activo()) {
            throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "SERVICIO_INACTIVO",
                    "El servicio no está disponible");
        }
        int barberia = catalogoRepo.barberiaDeServicio(servicioId).orElseThrow();
        List<BarberoDisponible> lista = barberos.listar(barberia, false).stream().map(b -> {
            JornadaEfectiva j = barberos.jornadaEfectiva(b.id(), dia);
            if (!j.trabaja()) return new BarberoDisponible(b, false, j.motivo(), 0, null);
            List<Franja> libres = reservas.disponibilidad(servicioId, b.id(), dia, reloj.ahora()).stream()
                    .filter(f -> "LIBRE".equals(f.estado())).toList();
            return new BarberoDisponible(b, true, null, libres.size(),
                    libres.isEmpty() ? null : libres.getFirst().horaInicio());
        }).toList();
        return new DisponibilidadBarberos(servicioId, dia, lista);
    }

    private Servicio servicioVisible(UsuarioActual actual, int servicioId) {
        Servicio s = catalogo.servicio(servicioId);
        if (actual.esRecepcion() && catalogoRepo.barberiaDeServicio(servicioId).orElse(-1) != catalogo.barberiaDe(actual)) {
            throw ApiException.sinPermiso("El servicio es de otra barbería");
        }
        return s;
    }
}
