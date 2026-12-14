package com.barberhub.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Casos 1-9 de la guía de pruebas del Sprint 03, contra el servidor HTTP real (puerto aleatorio)
 * y la BD real. Reloj fijo: jueves 12/11/2026 15:10. Se reserva el viernes 13/11/2026, cuando
 * Carlos (1) y Rubén (2) trabajan de 10:00 a 20:00, Mateo (3) de 14:00 a 20:00 y Sergi (4) está inactivo.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ReservasMultiBarberoTest {

    static final String DIA = "2026-11-13";
    static final int CARLOS = 1, RUBEN = 2, MATEO = 3, SERGI = 4;
    static final int CORTE = 1, FADE = 2, CORTE_BARBA = 3;

    @LocalServerPort
    int puerto;
    @Autowired
    ObjectMapper json;
    final HttpClient http = HttpClient.newHttpClient();

    @BeforeAll
    static void bd() {
        BaseDatosPruebas.reiniciar();
    }

    @BeforeEach
    void limpiarDia() throws Exception {
        // Cada caso empieza con el viernes vacío: se cancelan las reservas que hayan dejado otros casos
        String r = token("laura.gomez@navajastudio.example");
        for (JsonNode res : enviar("GET", "/reservas?fecha=" + DIA + "&estado=CONFIRMADA&limite=200", r, null)
                .cuerpo().get("reservas")) {
            enviar("POST", "/reservas/" + res.get("id").asInt() + "/cancelar", r, null);
        }
    }

    @Test
    @DisplayName("Caso 1: dos barberos distintos a la misma hora -> se aceptan las dos")
    void caso1() throws Exception {
        assertThat(reservar("alex.romero@mail.example", CORTE, CARLOS, "11:00").estado()).isEqualTo(201);
        assertThat(reservar("ivan.soto@mail.example", CORTE, RUBEN, "11:00").estado()).isEqualTo(201);
    }

    @Test
    @DisplayName("Caso 2: mismo barbero con solape parcial -> 409 FRANJA_OCUPADA")
    void caso2() throws Exception {
        assertThat(reservar("alex.romero@mail.example", FADE, CARLOS, "11:00").estado()).isEqualTo(201); // 11:00-11:45
        Respuesta r = reservar("ivan.soto@mail.example", CORTE, CARLOS, "11:30");                         // 11:30-12:00
        assertThat(r.estado()).isEqualTo(409);
        assertThat(r.codigo()).isEqualTo("FRANJA_OCUPADA");
        // También la que empieza antes y termina después: Corte + barba 10:30-11:30
        assertThat(reservar("ivan.soto@mail.example", CORTE_BARBA, CARLOS, "10:30").codigo()).isEqualTo("FRANJA_OCUPADA");
    }

    @Test
    @DisplayName("Caso 3: horarios consecutivos con el mismo barbero -> se aceptan")
    void caso3() throws Exception {
        assertThat(reservar("alex.romero@mail.example", CORTE, CARLOS, "11:00").estado()).isEqualTo(201); // 11:00-11:30
        assertThat(reservar("ivan.soto@mail.example", CORTE, CARLOS, "11:30").estado()).isEqualTo(201);  // 11:30-12:00
    }

    @Test
    @DisplayName("Caso 4: al cancelar, la franja vuelve a estar libre")
    void caso4() throws Exception {
        Respuesta r = reservar("alex.romero@mail.example", CORTE, CARLOS, "12:00");
        String alex = token("alex.romero@mail.example");
        assertThat(estadoFranja(alex, CORTE, CARLOS, "12:00")).isEqualTo("OCUPADA");
        assertThat(enviar("POST", "/reservas/" + r.cuerpo().get("id").asInt() + "/cancelar", alex, null).estado())
                .isEqualTo(200);
        assertThat(estadoFranja(alex, CORTE, CARLOS, "12:00")).isEqualTo("LIBRE");
        assertThat(reservar("ivan.soto@mail.example", CORTE, CARLOS, "12:00").estado()).isEqualTo(201);
    }

    @Test
    @DisplayName("Caso 5: barbero inactivo -> 400 BARBERO_INACTIVO")
    void caso5() throws Exception {
        Respuesta r = reservar("alex.romero@mail.example", CORTE, SERGI, "11:00");
        assertThat(r.estado()).isEqualTo(400);
        assertThat(r.codigo()).isEqualTo("BARBERO_INACTIVO");
    }

    @Test
    @DisplayName("Caso 6: fuera de la jornada del barbero -> 400 FUERA_DE_HORARIO")
    void caso6() throws Exception {
        assertThat(reservar("alex.romero@mail.example", CORTE, MATEO, "11:00").codigo()).isEqualTo("FUERA_DE_HORARIO");
        assertThat(reservar("alex.romero@mail.example", CORTE_BARBA, CARLOS, "19:30").codigo())
                .isEqualTo("FUERA_DE_HORARIO");
    }

    @RepeatedTest(5)
    @DisplayName("Caso 7: 10 peticiones simultáneas misma franja y barbero -> solo una 201")
    void caso7() throws Exception {
        List<String> clientes = List.of("alex.romero@mail.example", "ivan.soto@mail.example",
                "jordi.puig@mail.example", "sergio.lara@mail.example", "dani.ruiz@mail.example",
                "laia.serra@mail.example");
        List<String> tokens = new ArrayList<>();
        for (String c : clientes) tokens.add(token(c));
        int n = 10;
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Integer>> futuros = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String tk = tokens.get(i % tokens.size());
            String hora = i % 2 == 0 ? "17:00" : "16:30";   // 16:30 Fade (16:30-17:15) también se solapa
            int servicio = i % 2 == 0 ? CORTE : FADE;
            futuros.add(pool.submit(() -> {
                salida.await();
                return enviar("POST", "/reservas", tk, Map.of("servicioId", servicio, "barberoId", RUBEN,
                        "fecha", DIA, "horaInicio", hora)).estado();
            }));
        }
        salida.countDown();
        List<Integer> estados = new ArrayList<>();
        for (Future<Integer> f : futuros) estados.add(f.get());
        pool.shutdown();
        assertThat(estados).filteredOn(e -> e == 201).hasSize(1);
        assertThat(estados).filteredOn(e -> e == 201 || e == 409).hasSize(n);
    }

    @Test
    @DisplayName("Caso 8: reserva desde Android -> aparece en la columna de su barbero en la agenda de escritorio")
    void caso8() throws Exception {
        Respuesta r = reservar("alex.romero@mail.example", FADE, MATEO, "17:00");
        JsonNode agenda = enviar("GET", "/agenda?fecha=" + DIA, token("laura.gomez@navajastudio.example"), null).cuerpo();
        JsonNode columnaMateo = null;
        for (JsonNode c : agenda.get("barberos")) if (c.at("/barbero/id").asInt() == MATEO) columnaMateo = c;
        assertThat(columnaMateo).isNotNull();
        assertThat(columnaMateo.get("reservas").findValuesAsText("codigo")).contains(r.cuerpo().get("codigo").asText());
        for (JsonNode f : columnaMateo.get("franjas")) {
            if (f.get("hora").asText().equals("17:00")) assertThat(f.get("estado").asText()).isEqualTo("OCUPADA");
        }
    }

    @Test
    @DisplayName("Caso 9: reserva de recepción -> la franja sale ocupada en la app Android")
    void caso9() throws Exception {
        String laura = token("laura.gomez@navajastudio.example");
        Respuesta r = enviar("POST", "/reservas", laura, Map.of("servicioId", CORTE_BARBA, "barberoId", CARLOS,
                "fecha", DIA, "horaInicio", "18:00", "clienteId", 4, "origen", "TELEFONO"));
        assertThat(r.estado()).isEqualTo(201);
        String alex = token("alex.romero@mail.example");
        assertThat(estadoFranja(alex, CORTE, CARLOS, "18:00")).isEqualTo("OCUPADA");
        assertThat(estadoFranja(alex, CORTE, CARLOS, "18:30")).isEqualTo("OCUPADA");
        assertThat(estadoFranja(alex, CORTE, RUBEN, "18:00")).isEqualTo("LIBRE");
    }

    // ---- utilidades ------------------------------------------------------
    record Respuesta(int estado, JsonNode cuerpo) {
        String codigo() {
            return cuerpo.at("/error/codigo").asText();
        }
    }

    Respuesta reservar(String email, int servicio, int barbero, String hora) throws Exception {
        return enviar("POST", "/reservas", token(email),
                Map.of("servicioId", servicio, "barberoId", barbero, "fecha", DIA, "horaInicio", hora));
    }

    String estadoFranja(String token, int servicio, int barbero, String hora) throws Exception {
        JsonNode d = enviar("GET", "/disponibilidad?servicioId=" + servicio + "&barberoId=" + barbero + "&fecha=" + DIA,
                token, null).cuerpo();
        for (JsonNode f : d.get("franjas")) if (f.get("horaInicio").asText().equals(hora)) return f.get("estado").asText();
        return null;
    }

    String token(String email) throws Exception {
        return enviar("POST", "/auth/login", null, Map.of("email", email, "password", "Barber2026!"))
                .cuerpo().get("token").asText();
    }

    Respuesta enviar(String metodo, String ruta, String token, Object cuerpo) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/api/v1" + ruta))
                .header("Content-Type", "application/json")
                .method(metodo, cuerpo == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(cuerpo)));
        if (token != null) b.header("Authorization", "Bearer " + token);
        HttpResponse<String> res = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        return new Respuesta(res.statusCode(), res.body().isEmpty() ? null : json.readTree(res.body()));
    }
}
