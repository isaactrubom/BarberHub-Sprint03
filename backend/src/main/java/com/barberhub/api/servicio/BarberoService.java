package com.barberhub.api.servicio;

import com.barberhub.api.dto.BarberoDto.Ausencia;
import com.barberhub.api.dto.BarberoDto.AusenciaPeticion;
import com.barberhub.api.dto.BarberoDto.Barbero;
import com.barberhub.api.dto.BarberoDto.BarberoPeticion;
import com.barberhub.api.dto.BarberoDto.JornadaDia;
import com.barberhub.api.dto.BarberoDto.JornadaSemanal;
import com.barberhub.api.dto.ComunDto.DetalleError;
import com.barberhub.api.dto.ReservaDto.Reserva;
import com.barberhub.api.error.ApiException;
import com.barberhub.api.repositorio.BarberoRepositorio;
import com.barberhub.api.repositorio.BarberoRepositorio.BarberoBd;
import com.barberhub.api.repositorio.ReservaRepositorio;
import com.barberhub.api.seguridad.UsuarioActual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/** Gestión de barberos (recepción) y consulta pública para la app. */
@Service
public class BarberoService {

    private final BarberoRepositorio repo;
    private final ReservaRepositorio reservas;
    private final CatalogoService catalogo;
    private final AlmacenImagenes imagenes;
    private final Reloj reloj;

    public BarberoService(BarberoRepositorio repo, ReservaRepositorio reservas, CatalogoService catalogo,
                          AlmacenImagenes imagenes, Reloj reloj) {
        this.repo = repo;
        this.reservas = reservas;
        this.catalogo = catalogo;
        this.imagenes = imagenes;
        this.reloj = reloj;
    }

    public List<Barbero> listar(UsuarioActual actual, boolean incluirInactivos) {
        if (incluirInactivos && (actual == null || !actual.esRecepcion())) {
            throw ApiException.sinPermiso("Solo recepción puede ver los barberos desactivados");
        }
        return repo.listar(catalogo.barberiaDe(actual), incluirInactivos);
    }

    public Barbero buscar(int id) {
        return existente(id).dto();
    }

    public Barbero crear(UsuarioActual actual, BarberoPeticion p) {
        int id = repo.insertar(catalogo.barberiaDe(actual), p.nombre().trim(), p.apellidos().trim(),
                vacioANull(p.especialidad()), p.activo() == null || p.activo());
        return buscar(id);
    }

    public Barbero modificar(UsuarioActual actual, int id, BarberoPeticion p) {
        propio(actual, id);
        repo.actualizar(id, p.nombre().trim(), p.apellidos().trim(), vacioANull(p.especialidad()));
        if (p.activo() != null) cambiarEstado(actual, id, p.activo());
        return buscar(id);
    }

    public Barbero cambiarEstado(UsuarioActual actual, int id, boolean activo) {
        propio(actual, id);
        if (!activo) {
            Conflictos.siHay(reservas.futurasDeBarbero(id, reloj.ahora()),
                    "El barbero tiene reservas confirmadas pendientes");
        }
        repo.estado(id, activo);
        return buscar(id);
    }

    public Barbero cambiarFoto(UsuarioActual actual, int id, MultipartFile archivo) {
        propio(actual, id);
        repo.foto(id, imagenes.guardar("barberos", id, archivo));
        return buscar(id);
    }

    public JornadaSemanal jornada(int id) {
        existente(id);
        return new JornadaSemanal(id, repo.jornada(id));
    }

    @Transactional
    public JornadaSemanal cambiarJornada(UsuarioActual actual, int id, List<JornadaDia> dias) {
        propio(actual, id);
        CatalogoService.validarSemana(dias.stream().map(JornadaDia::dia).toList());
        List<DetalleError> errores = new ArrayList<>();
        for (JornadaDia d : dias) {
            if (Boolean.TRUE.equals(d.trabaja())) CatalogoService.validarRango(d.dia(), d.horaInicio(), d.horaFin(), errores);
        }
        if (!errores.isEmpty()) throw ApiException.datosNoValidos("Revisa la jornada", errores);
        List<Reserva> afectadas = reservas.futurasDeBarbero(id, reloj.ahora()).stream().filter(r -> {
            JornadaDia d = dias.get(r.fecha().getDayOfWeek().getValue() - 1);
            return !Boolean.TRUE.equals(d.trabaja()) || CatalogoService.fueraDe(r, d.horaInicio(), d.horaFin());
        }).toList();
        Conflictos.siHay(afectadas, "La nueva jornada deja reservas fuera");
        repo.reemplazarJornada(id, dias);
        return jornada(id);
    }

    public List<Ausencia> ausencias(UsuarioActual actual, int id) {
        propio(actual, id);
        return repo.ausencias(id, reloj.hoy().minusDays(30));
    }

    public Ausencia crearAusencia(UsuarioActual actual, int id, AusenciaPeticion p) {
        propio(actual, id);
        if (p.fechaFin().isBefore(p.fechaInicio())) {
            throw ApiException.datosNoValidos("La fecha de fin es anterior a la de inicio",
                    List.of(new DetalleError("fechaFin", "Debe ser igual o posterior a la de inicio")));
        }
        Conflictos.siHay(reservas.futurasDeBarbero(id, reloj.ahora()).stream()
                        .filter(r -> !r.fecha().isBefore(p.fechaInicio()) && !r.fecha().isAfter(p.fechaFin())).toList(),
                "El barbero tiene reservas en esas fechas");
        int idAusencia = repo.insertarAusencia(id, p.fechaInicio(), p.fechaFin(), p.motivo().trim());
        return repo.ausencia(id, idAusencia).orElseThrow();
    }

    public void borrarAusencia(UsuarioActual actual, int id, int idAusencia) {
        propio(actual, id);
        repo.ausencia(id, idAusencia).orElseThrow(() -> ApiException.noEncontrado("RECURSO_NO_ENCONTRADO",
                "La ausencia no existe"));
        repo.borrarAusencia(idAusencia);
    }

    BarberoBd existente(int id) {
        return repo.buscar(id).orElseThrow(() -> ApiException.noEncontrado("BARBERO_NO_ENCONTRADO",
                "El barbero no existe"));
    }

    private BarberoBd propio(UsuarioActual actual, int id) {
        BarberoBd b = existente(id);
        if (b.idBarberia() != catalogo.barberiaDe(actual)) {
            throw ApiException.sinPermiso("El barbero es de otra barbería");
        }
        return b;
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
