package com.barberhub.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

/**
 * Pruebas de contrato (SDD): recorren las operaciones del OpenAPI, en casos de éxito y de
 * error, y validan cada petición y respuesta contra el YAML (ver ApiPruebaBase).
 */
class ContratoOpenApiTest extends ApiPruebaBase {

    static final List<String> DIAS = List.of("LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO", "DOMINGO");

    @Test
    void autenticacion() throws Exception {
        JsonNode ok = llamar(POST, "/auth/login", null,
                Map.of("email", "alex.romero@mail.example", "password", "Barber2026!"), 200);
        assertThat(ok.at("/usuario/rol").asText()).isEqualTo("CLIENTE");
        llamar(POST, "/auth/login", null, Map.of("email", "alex.romero@mail.example", "password", "mala"), 401);
        llamar(POST, "/auth/login", null, Map.of("email", "nora.castells@mail.example", "password", "Barber2026!"), 403);
        llamar(POST, "/auth/login", null, Map.of("email", "no-es-email", "password", "x"), 400);

        Map<String, Object> registro = new HashMap<>(Map.of("nombre", "Carla", "apellidos", "Molina",
                "email", "carla.contrato@mail.example", "password", "Corte2027", "aceptaPrivacidad", true));
        JsonNode nuevo = llamar(POST, "/auth/registro", null, registro, 201);
        assertThat(nuevo.at("/usuario/estado").asText()).isEqualTo("ACTIVA");
        llamar(POST, "/auth/registro", null, registro, 409);
        registro.put("password", "corta");
        registro.put("email", "otra@mail.example");
        llamar(POST, "/auth/registro", null, registro, 400);
    }

    @Test
    void perfil() throws Exception {
        String t = token("ivan.soto@mail.example");
        llamar(GET, "/usuarios/me", t, null, 200);
        llamar(GET, "/usuarios/me", null, null, 401);
        llamar(GET, "/usuarios/me", "token.falso.x", null, 401);
        JsonNode p = llamar(PATCH, "/usuarios/me", t, Map.of("telefono", "600 000 199"), 200);
        assertThat(p.get("telefono").asText()).isEqualTo("600 000 199");
        llamar(PATCH, "/usuarios/me", t, Map.of("telefono", "12"), 400);
        llamar(PATCH, "/usuarios/me", t, Map.of("email", "alex.romero@mail.example"), 409);
        llamar(PUT, "/usuarios/me/password", t, Map.of("passwordActual", "mala", "passwordNueva", "Nueva2027",
                "passwordRepetida", "Nueva2027"), 400);
        llamar(PUT, "/usuarios/me/password", t, Map.of("passwordActual", "Barber2026!", "passwordNueva", "Nueva2027",
                "passwordRepetida", "Otra2027"), 400);
        llamar(DELETE, "/usuarios/me/avatar", t, null, 200);
    }

    @Test
    void barberia_y_dias_especiales() throws Exception {
        String r = laura();
        JsonNode b = llamar(GET, "/barberia", null, null, 200);
        assertThat(b.get("horario")).hasSize(7);
        llamar(GET, "/barberia/dias-especiales?desde=2026-12-01&hasta=2027-01-31", null, null, 200);
        JsonNode d = llamar(POST, "/barberia/dias-especiales", r,
                Map.of("fecha", "2027-03-19", "cerrado", true, "descripcion", "Sant Josep"), 201);
        llamar(POST, "/barberia/dias-especiales", r,
                Map.of("fecha", "2027-03-19", "cerrado", true, "descripcion", "Otra vez"), 409);
        // Hay reservas confirmadas el 03/12/2026: no se puede cerrar ese día
        JsonNode c = llamar(POST, "/barberia/dias-especiales", r,
                Map.of("fecha", "2026-12-03", "cerrado", true, "descripcion", "Obras"), 409);
        assertThat(c.at("/error/codigo").asText()).isEqualTo("CONFLICTO_RESERVAS");
        llamar(POST, "/barberia/dias-especiales", r,
                Map.of("fecha", "2027-04-01", "cerrado", false, "descripcion", "Sin horas"), 400);
        llamar(DELETE, "/barberia/dias-especiales/" + d.get("id").asInt(), r, null, 204);
        llamar(DELETE, "/barberia/dias-especiales/9999", r, null, 404);
        llamar(PUT, "/barberia/horario", alex(), Map.of("dias", horarioBarberia("20:00")), 403);
        llamar(PUT, "/barberia/horario", r, Map.of("dias", horarioBarberia("20:00")), 200);
        // Cerrar a las 18:00 dejaría fuera reservas confirmadas de diciembre
        llamar(PUT, "/barberia/horario", r, Map.of("dias", horarioBarberia("18:00")), 409);
    }

    @Test
    void servicios() throws Exception {
        String r = laura();
        assertThat(llamar(GET, "/servicios", null, null, 200)).hasSize(6);
        assertThat(llamar(GET, "/servicios?incluirInactivos=true", r, null, 200)).hasSize(7);
        llamar(GET, "/servicios?incluirInactivos=true", alex(), null, 403);
        llamar(GET, "/servicios/2", null, null, 200);
        llamar(GET, "/servicios/99", null, null, 404);
        Map<String, Object> nuevo = Map.of("nombre", "Tinte de barba", "descripcion", "Coloración de la barba.",
                "precio", 12.0, "duracionMin", 30);
        JsonNode s = llamar(POST, "/servicios", r, nuevo, 201);
        llamar(POST, "/servicios", r, nuevo, 409);
        llamar(POST, "/servicios", alex(), nuevo, 403);
        llamar(POST, "/servicios", r, Map.of("nombre", "", "descripcion", "x", "precio", -1, "duracionMin", 2), 400);
        llamar(PUT, "/servicios/" + s.get("id").asInt(), r, Map.of("nombre", "Tinte de barba",
                "descripcion", "Coloración semipermanente.", "precio", 13.5, "duracionMin", 30), 200);
        JsonNode off = llamar(PATCH, "/servicios/" + s.get("id").asInt() + "/estado", r, Map.of("activo", false), 200);
        assertThat(off.get("activo").asBoolean()).isFalse();
        llamar(PATCH, "/servicios/99/estado", r, Map.of("activo", false), 404);
    }

    @Test
    void barberos() throws Exception {
        String r = laura();
        assertThat(llamar(GET, "/barberos", null, null, 200)).hasSize(3);
        assertThat(llamar(GET, "/barberos?incluirInactivos=true", r, null, 200)).hasSize(4);
        llamar(GET, "/barberos/1", null, null, 200);
        llamar(GET, "/barberos/99", null, null, 404);
        JsonNode b = llamar(POST, "/barberos", r, Map.of("nombre", "Aitor", "apellidos", "Gil",
                "especialidad", "Diseños"), 201);
        int id = b.get("id").asInt();
        llamar(POST, "/barberos", r, Map.of("nombre", "", "apellidos", "Gil"), 400);
        llamar(PUT, "/barberos/" + id, r, Map.of("nombre", "Aitor", "apellidos", "Gil Sanz"), 200);
        JsonNode j = llamar(GET, "/barberos/" + id + "/horario", null, null, 200);
        assertThat(j.get("dias")).hasSize(7);
        llamar(PUT, "/barberos/" + id + "/horario", r, Map.of("dias", jornada("10:00", "16:00")), 200);
        llamar(PUT, "/barberos/" + id + "/horario", r, Map.of("dias", jornada("16:00", "10:00")), 400);
        // Mateo tiene reservas confirmadas: no se puede desactivar ni dejarle sin jornada esa tarde
        assertThat(llamar(PATCH, "/barberos/3/estado", r, Map.of("activo", false), 409).at("/error/codigo").asText())
                .isEqualTo("CONFLICTO_RESERVAS");
        llamar(PATCH, "/barberos/" + id + "/estado", r, Map.of("activo", false), 200);
        llamar(GET, "/barberos/2/ausencias", r, null, 200);
        JsonNode a = llamar(POST, "/barberos/1/ausencias", r, Map.of("fechaInicio", "2027-02-15",
                "fechaFin", "2027-02-19", "motivo", "Formación"), 201);
        llamar(POST, "/barberos/1/ausencias", r, Map.of("fechaInicio", "2026-12-03", "fechaFin", "2026-12-03",
                "motivo", "Médico"), 409);
        llamar(POST, "/barberos/1/ausencias", r, Map.of("fechaInicio", "2027-02-20", "fechaFin", "2027-02-10",
                "motivo", "Mal"), 400);
        llamar(DELETE, "/barberos/1/ausencias/" + a.get("id").asInt(), r, null, 204);
        llamar(POST, "/barberos", alex(), Map.of("nombre", "X", "apellidos", "Y"), 403);
    }

    @Test
    void disponibilidad() throws Exception {
        String t = alex();
        JsonNode lista = llamar(GET, "/disponibilidad/barberos?servicioId=2&fecha=2026-11-12", t, null, 200);
        assertThat(lista.get("barberos")).hasSize(3);
        JsonNode d = llamar(GET, "/disponibilidad?servicioId=2&barberoId=1&fecha=2026-11-12", t, null, 200);
        assertThat(d.get("trabaja").asBoolean()).isTrue();
        JsonNode dom = llamar(GET, "/disponibilidad?servicioId=2&barberoId=1&fecha=2026-11-15", t, null, 200);
        assertThat(dom.get("motivo").asText()).isEqualTo("CERRADO");
        llamar(GET, "/disponibilidad?servicioId=2&barberoId=4&fecha=2026-11-13", t, null, 400);
        llamar(GET, "/disponibilidad?servicioId=7&barberoId=1&fecha=2026-11-13", t, null, 400);
        llamar(GET, "/disponibilidad?servicioId=99&barberoId=1&fecha=2026-11-13", t, null, 404);
        llamar(GET, "/disponibilidad?servicioId=2&barberoId=99&fecha=2026-11-13", t, null, 404);
        llamar(GET, "/disponibilidad?servicioId=2&barberoId=1&fecha=13-11-2026", t, null, 400);
        llamar(GET, "/disponibilidad?servicioId=2&barberoId=1", null, null, 401);
    }

    @Test
    void reservas_y_agenda() throws Exception {
        String t = alex();
        String r = laura();
        JsonNode nueva = llamar(POST, "/reservas", token("jordi.puig@mail.example"),
                Map.of("servicioId", 2, "barberoId", 2, "fecha", "2026-11-13", "horaInicio", "15:30"), 201);
        assertThat(nueva.at("/barbero/id").asInt()).isEqualTo(2);
        assertThat(nueva.get("origen").asText()).isEqualTo("APP");
        llamar(POST, "/reservas", t, Map.of("servicioId", 2, "barberoId", 2, "fecha", "2026-11-13",
                "horaInicio", "15:00"), 409);
        llamar(POST, "/reservas", t, Map.of("servicioId", 2, "barberoId", 3, "fecha", "2026-11-13",
                "horaInicio", "11:00"), 400);
        llamar(POST, "/reservas", t, Map.of("servicioId", 2, "barberoId", 1, "fecha", "2026-11-13",
                "horaInicio", "11:00", "clienteId", 3), 400);
        llamar(POST, "/reservas", token("ivan.soto@mail.example"), Map.of("servicioId", 99, "barberoId", 1,
                "fecha", "2026-11-13", "horaInicio", "11:00"), 404);
        JsonNode tel = llamar(POST, "/reservas", r, Map.of("servicioId", 1, "barberoId", 3, "fecha", "2026-11-13",
                "horaInicio", "17:00", "clienteId", 5, "origen", "TELEFONO"), 201);
        llamar(POST, "/reservas", r, Map.of("servicioId", 1, "barberoId", 3, "fecha", "2026-11-13",
                "horaInicio", "18:00"), 400);

        llamar(GET, "/reservas?fecha=2026-11-12&barberoId=2", r, null, 200);
        assertThat(llamar(GET, "/reservas?q=vidal", r, null, 200).get("total").asInt()).isGreaterThan(0);
        llamar(GET, "/reservas?estado=RARO", r, null, 400);
        llamar(GET, "/reservas", t, null, 403);
        llamar(GET, "/reservas/142", t, null, 200);
        llamar(GET, "/reservas/128", t, null, 403);
        llamar(GET, "/reservas/9999", r, null, 404);
        llamar(PATCH, "/reservas/139", r, Map.of("observaciones", "Llamar si hay retraso"), 200);
        llamar(PATCH, "/reservas/128", r, Map.of("estado", "REALIZADA"), 409);
        JsonNode re = llamar(PUT, "/reservas/" + tel.get("id").asInt() + "/reasignar", r,
                Map.of("barberoId", 1, "fecha", "2026-11-13", "horaInicio", "12:00"), 200);
        assertThat(re.get("codigo").asText()).isEqualTo(tel.get("codigo").asText());
        llamar(PUT, "/reservas/" + tel.get("id").asInt() + "/reasignar", r,
                Map.of("barberoId", 2, "fecha", "2026-11-13", "horaInicio", "15:30"), 409);
        llamar(POST, "/reservas/143/cancelar", t, null, 200);
        llamar(POST, "/reservas/143/cancelar", t, null, 409);
        llamar(POST, "/reservas/145/cancelar", t, null, 403);
        llamar(POST, "/reservas/9999/cancelar", t, null, 404);

        llamar(GET, "/usuarios/me/reservas?tipo=proximas", t, null, 200);
        llamar(GET, "/usuarios/me/reservas?tipo=historial", t, null, 200);
        llamar(GET, "/usuarios/me/reservas?tipo=otro", t, null, 400);
        llamar(GET, "/usuarios/me/reservas", r, null, 403);

        JsonNode agenda = llamar(GET, "/agenda?fecha=2026-11-12", r, null, 200);
        assertThat(agenda.get("barberos")).hasSize(3);
        llamar(GET, "/agenda?fecha=2026-11-15", r, null, 200);
        llamar(GET, "/agenda", t, null, 403);
    }

    @Test
    void clientes() throws Exception {
        String r = laura();
        assertThat(llamar(GET, "/clientes?q=vidal", r, null, 200)).isNotEmpty();
        JsonNode c = llamar(POST, "/clientes", r, Map.of("nombre", "Pol", "apellidos", "Roca",
                "telefono", "600 000 110"), 201);
        assertThat(c.get("estado").asText()).isEqualTo("SIN_CUENTA");
        llamar(POST, "/clientes", r, Map.of("nombre", "Pol", "apellidos", "Roca", "telefono", "12"), 400);
        llamar(POST, "/clientes", r, Map.of("nombre", "Pol", "apellidos", "Roca", "telefono", "600 000 111",
                "email", "alex.romero@mail.example"), 409);
        llamar(GET, "/clientes/4", r, null, 200);
        llamar(GET, "/clientes/999", r, null, 404);
        llamar(GET, "/clientes", alex(), null, 403);
    }

    static List<Map<String, Object>> horarioBarberia(String cierre) {
        return DIAS.stream().map(d -> {
            Map<String, Object> m = new HashMap<>();
            boolean abierto = !d.equals("DOMINGO");
            m.put("dia", d);
            m.put("abierto", abierto);
            m.put("horaApertura", abierto ? "10:00" : null);
            m.put("horaCierre", abierto ? (d.equals("SABADO") ? "14:00" : cierre) : null);
            return m;
        }).toList();
    }

    static List<Map<String, Object>> jornada(String inicio, String fin) {
        return DIAS.stream().map(d -> {
            Map<String, Object> m = new HashMap<>();
            boolean trabaja = d.equals("LUNES") || d.equals("MIERCOLES") || d.equals("VIERNES");
            m.put("dia", d);
            m.put("trabaja", trabaja);
            m.put("horaInicio", trabaja ? inicio : null);
            m.put("horaFin", trabaja ? fin : null);
            return m;
        }).toList();
    }
}
