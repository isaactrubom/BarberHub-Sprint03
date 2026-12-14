package com.barberhub.api.servicio;

import com.barberhub.api.dto.AgendaDto.Agenda;
import com.barberhub.api.dto.AgendaDto.ColumnaBarbero;
import com.barberhub.api.dto.AgendaDto.FranjaAgenda;
import com.barberhub.api.dto.AgendaDto.Resumen;
import com.barberhub.api.dto.BarberiaDto.DiaEspecial;
import com.barberhub.api.dto.BarberiaDto.DiaHorario;
import com.barberhub.api.dto.BarberoDto.Barbero;
import com.barberhub.api.dto.ReservaDto.Reserva;
import com.barberhub.api.repositorio.BarberoRepositorio;
import com.barberhub.api.repositorio.BarberoRepositorio.JornadaEfectiva;
import com.barberhub.api.repositorio.CatalogoRepositorio;
import com.barberhub.api.repositorio.Formatos;
import com.barberhub.api.repositorio.ReservaRepositorio;
import com.barberhub.api.seguridad.UsuarioActual;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Agenda diaria de recepción con una columna por barbero. */
@Service
public class AgendaService {

    private final CatalogoRepositorio catalogoRepo;
    private final BarberoRepositorio barberos;
    private final ReservaRepositorio reservas;
    private final CatalogoService catalogo;
    private final Reloj reloj;

    public AgendaService(CatalogoRepositorio catalogoRepo, BarberoRepositorio barberos, ReservaRepositorio reservas,
                         CatalogoService catalogo, Reloj reloj) {
        this.catalogoRepo = catalogoRepo;
        this.barberos = barberos;
        this.reservas = reservas;
        this.catalogo = catalogo;
        this.reloj = reloj;
    }

    public Agenda agenda(UsuarioActual actual, LocalDate fecha) {
        LocalDate dia = fecha != null ? fecha : reloj.hoy();
        int b = catalogo.barberiaDe(actual);
        int intervalo = catalogoRepo.intervalo(b);

        // Horario de la barbería ese día: día especial o, si no hay, el semanal
        Optional<DiaEspecial> especial = catalogoRepo.diasEspeciales(b, dia, dia).stream().findFirst();
        String motivo = null;
        LocalTime apertura = null, cierre = null;
        if (especial.isPresent()) {
            if (especial.get().cerrado()) motivo = "FESTIVO";
            else {
                apertura = Formatos.parseHora(especial.get().horaApertura());
                cierre = Formatos.parseHora(especial.get().horaCierre());
            }
        } else {
            DiaHorario d = catalogoRepo.horario(b).get(dia.getDayOfWeek().getValue() - 1);
            if (!d.abierto()) motivo = "CERRADO";
            else {
                apertura = Formatos.parseHora(d.horaApertura());
                cierre = Formatos.parseHora(d.horaCierre());
            }
        }

        List<Reserva> delDia = reservas.delDia(b, dia);
        List<ColumnaBarbero> columnas = new ArrayList<>();
        for (Barbero barbero : barberos.listar(b, true)) {
            List<Reserva> suyas = delDia.stream().filter(r -> r.barbero().id().equals(barbero.id())).toList();
            if (!barbero.activo() && suyas.isEmpty()) continue;   // inactivos solo si tienen citas ese día
            JornadaEfectiva j = barberos.jornadaEfectiva(barbero.id(), dia);
            columnas.add(new ColumnaBarbero(barbero, j.trabaja() && barbero.activo(), j.motivo(),
                    Formatos.hora(j.inicio()), Formatos.hora(j.fin()),
                    franjas(apertura, cierre, intervalo, j, suyas), suyas));
        }

        int canceladas = (int) delDia.stream().filter(r -> "CANCELADA".equals(r.estado())).count();
        int realizadas = (int) delDia.stream().filter(r -> "REALIZADA".equals(r.estado())).count();
        int porAtender = (int) delDia.stream().filter(r -> "CONFIRMADA".equals(r.estado())).count();
        return new Agenda(dia, motivo == null, motivo, Formatos.hora(apertura), Formatos.hora(cierre), intervalo,
                new Resumen(delDia.size() - canceladas, porAtender, realizadas, canceladas), columnas,
                reloj.ahora().atZone(Formatos.ZONA).toOffsetDateTime());
    }

    private static List<FranjaAgenda> franjas(LocalTime apertura, LocalTime cierre, int intervalo, JornadaEfectiva j,
                                              List<Reserva> suyas) {
        List<FranjaAgenda> lista = new ArrayList<>();
        if (apertura == null) return lista;
        for (LocalTime t = apertura; t.isBefore(cierre); t = t.plusMinutes(intervalo)) {
            String h = Formatos.hora(t);
            Reserva ocupa = suyas.stream()
                    .filter(r -> !"CANCELADA".equals(r.estado()))
                    .filter(r -> r.horaInicio().compareTo(h) <= 0 && r.horaFin().compareTo(h) > 0)
                    .findFirst().orElse(null);
            String estado;
            if (ocupa != null) estado = "OCUPADA";
            else if (!j.trabaja() || t.isBefore(j.inicio()) || !t.isBefore(j.fin())) estado = "FUERA_DE_JORNADA";
            else estado = "LIBRE";
            lista.add(new FranjaAgenda(h, estado, ocupa == null ? null : ocupa.id()));
            if (t.plusMinutes(intervalo).isBefore(t)) break;   // evita dar la vuelta a medianoche
        }
        return lista;
    }
}
