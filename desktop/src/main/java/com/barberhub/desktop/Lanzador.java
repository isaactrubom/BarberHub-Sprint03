package com.barberhub.desktop;

/**
 * Punto de entrada del JAR ejecutable. Se separa de BarberHubApp (que extiende Application)
 * para que el JAR "fat" arranque JavaFX sin necesidad de module-path.
 *
 * Opciones:
 *   --api=http://servidor:8080/api/v1   URL de la API (por defecto http://localhost:8080/api/v1)
 *   --demo                              sin backend: datos simulados del contrato OpenAPI
 */
public final class Lanzador {
    private Lanzador() {
    }

    public static void main(String[] args) {
        BarberHubApp.main(args);
    }
}
