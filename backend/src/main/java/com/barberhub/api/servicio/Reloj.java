package com.barberhub.api.servicio;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** "Ahora" de negocio en la zona de la barbería (se pasa a los procedimientos como p_ahora). */
@Component
public class Reloj {
    private final Clock clock;

    public Reloj(Clock clock) {
        this.clock = clock;
    }

    public LocalDateTime ahora() {
        return LocalDateTime.now(clock).withNano(0);
    }

    public LocalDate hoy() {
        return LocalDate.now(clock);
    }
}
