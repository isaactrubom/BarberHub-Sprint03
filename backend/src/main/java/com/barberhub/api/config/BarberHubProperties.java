package com.barberhub.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuración propia (application.yml, prefijo "barberhub").
 *
 * @param jwtSecreto    clave HS256 (mínimo 32 caracteres). Se pasa por variable de entorno BH_JWT_SECRET.
 * @param jwtDuracion   validez del token (8 h por defecto).
 * @param zonaHoraria   zona de la barbería; "ahora" se calcula en esta zona.
 * @param relojFijo     opcional, fija el "ahora" (ISO local, p. ej. 2026-11-12T15:10) para demos y pruebas.
 * @param directorioSubidas carpeta donde se guardan avatares y fotos de barberos.
 * @param barberiaPorDefecto barbería que ven los clientes de la app (en esta entrega solo hay una).
 */
@ConfigurationProperties(prefix = "barberhub")
public record BarberHubProperties(
        String jwtSecreto,
        Duration jwtDuracion,
        String zonaHoraria,
        String relojFijo,
        String directorioSubidas,
        Integer barberiaPorDefecto) {

    public BarberHubProperties {
        if (jwtDuracion == null) jwtDuracion = Duration.ofHours(8);
        if (zonaHoraria == null || zonaHoraria.isBlank()) zonaHoraria = "Europe/Madrid";
        if (directorioSubidas == null || directorioSubidas.isBlank()) directorioSubidas = "./uploads";
        if (barberiaPorDefecto == null) barberiaPorDefecto = 1;
    }
}
