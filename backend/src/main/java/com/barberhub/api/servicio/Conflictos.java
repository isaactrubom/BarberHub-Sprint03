package com.barberhub.api.servicio;

import com.barberhub.api.dto.ComunDto.DetalleError;
import com.barberhub.api.dto.ReservaDto.Reserva;
import com.barberhub.api.error.ApiException;

import java.time.format.DateTimeFormatter;
import java.util.List;

/** Error 409 CONFLICTO_RESERVAS: un cambio de horario dejaría reservas confirmadas fuera de la jornada. */
final class Conflictos {
    private static final DateTimeFormatter DD_MM = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Conflictos() {
    }

    static void siHay(List<Reserva> afectadas, String mensaje) {
        if (afectadas.isEmpty()) return;
        List<DetalleError> detalles = afectadas.stream().limit(20)
                .map(r -> new DetalleError(r.codigo(), r.fecha().format(DD_MM) + " " + r.horaInicio() + "–"
                        + r.horaFin() + " · " + r.cliente().nombreCompleto() + " · " + r.barbero().nombreCompleto()))
                .toList();
        throw new ApiException(org.springframework.http.HttpStatus.CONFLICT, "CONFLICTO_RESERVAS",
                mensaje + " (" + afectadas.size() + " reserva(s) afectada(s)). Reasígnalas o cancélalas antes.",
                detalles);
    }
}
