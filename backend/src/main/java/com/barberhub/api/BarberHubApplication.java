package com.barberhub.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** API REST de BarberHub: backend único para la app Android (clientes) y la de escritorio (recepción). */
@SpringBootApplication
@ConfigurationPropertiesScan
public class BarberHubApplication {
    public static void main(String[] args) {
        SpringApplication.run(BarberHubApplication.class, args);
    }
}
