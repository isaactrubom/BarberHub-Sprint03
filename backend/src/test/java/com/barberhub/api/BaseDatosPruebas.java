package com.barberhub.api;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Recrea la BD de pruebas "barberhub_test" ejecutando el mismo script de instalación
 * (database/barberhub.sql) con el cliente "mariadb". Así las pruebas usan exactamente
 * las mismas tablas, procedimientos y triggers que la aplicación.
 */
public final class BaseDatosPruebas {

    private BaseDatosPruebas() {
    }

    public static synchronized void reiniciar() {
        try {
            String script = Files.readString(Path.of("..", "database", "barberhub.sql"), StandardCharsets.UTF_8)
                    .replace("DROP DATABASE IF EXISTS barberhub;", "DROP DATABASE IF EXISTS barberhub_test;")
                    .replace("CREATE DATABASE barberhub\n", "CREATE DATABASE barberhub_test\n")
                    .replace("USE barberhub;", "USE barberhub_test;");
            List<String> cmd = new ArrayList<>(List.of("mariadb", "-u", env("BH_TEST_DB_USER", "root")));
            String pass = env("BH_TEST_DB_PASSWORD", "");
            if (!pass.isEmpty()) cmd.add("-p" + pass);
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            p.getOutputStream().write(script.getBytes(StandardCharsets.UTF_8));
            p.getOutputStream().close();
            String salida = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.waitFor() != 0) {
                throw new IllegalStateException("No se pudo crear barberhub_test: " + salida);
            }
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException("Hace falta MariaDB y el cliente 'mariadb' en el PATH", e);
        }
    }

    private static String env(String nombre, String defecto) {
        String v = System.getenv(nombre);
        return v == null ? defecto : v;
    }
}
