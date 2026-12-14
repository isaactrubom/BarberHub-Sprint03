package com.barberhub.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Reloj único de la aplicación. Permite fijar la hora en demos y pruebas sin tocar el sistema. */
@Configuration
public class RelojConfig {

    @Bean
    public Clock clock(BarberHubProperties props) {
        ZoneId zona = ZoneId.of(props.zonaHoraria());
        if (props.relojFijo() != null && !props.relojFijo().isBlank()) {
            return Clock.fixed(LocalDateTime.parse(props.relojFijo()).atZone(zona).toInstant(), zona);
        }
        return Clock.system(zona);
    }
}
