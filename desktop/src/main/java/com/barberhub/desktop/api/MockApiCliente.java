package com.barberhub.desktop.api;

import com.barberhub.desktop.modelo.Dto.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Modo demo SIN backend (arranque con --demo). Devuelve los ejemplos del propio contrato
 * OpenAPI (api/barberhub_openapi.yaml), así la interfaz se puede desarrollar y enseñar en
 * paralelo al servidor (desacoplamiento mediante mocks, SDD).
 * La app muestra siempre una franja "MODO DEMO · datos simulados": nada de esto es real.
 */
public class MockApiCliente implements ApiCliente {

    private final JsonNode paths;
    private final ObjectMapper json = HttpApiCliente.JSON;

    public MockApiCliente() {
        try (InputStream in = MockApiCliente.class.getResourceAsStream("/contrato/barberhub_openapi.yaml")) {
            paths = new ObjectMapper(new YAMLFactory()).readTree(in).get("paths");
        } catch (IOException e) {
            throw new IllegalStateException("No se encuentra el contrato OpenAPI empaquetado", e);
        }
    }

    @Override public boolean esSimulado() { return true; }

    /** Ejemplo de respuesta del contrato: paths[ruta][metodo].responses[codigo].content.application/json.examples[nombre]. */
    private <T> CompletableFuture<T> ejemplo(String ruta, String metodo, String codigo, String nombre, TypeReference<T> tipo) {
        JsonNode valor = paths.path(ruta).path(metodo).path("responses").path(codigo).path("content")
                .path("application/json").path("examples").path(nombre).path("value");
        if (valor.isMissingNode()) {
            return CompletableFuture.failedFuture(new ApiException(404, "RECURSO_NO_ENCONTRADO",
                    "El contrato no tiene ejemplo para " + metodo.toUpperCase() + " " + ruta, List.of()));
        }
        // Pequeña espera para que se vea el estado "cargando", igual que con red real
        return CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(250); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            return json.convertValue(valor, tipo);
        });
    }

    private static <T> CompletableFuture<T> noDisponible() {
        return CompletableFuture.failedFuture(new ApiException(409, "MODO_DEMO",
                "En modo demo los datos son de solo lectura. Arranca sin --demo para trabajar con el servidor.", List.of()));
    }

    @Override public CompletableFuture<AuthRespuesta> login(String email, String password) {
        return ejemplo("/auth/login", "post", "200", "login_recepcion", new TypeReference<>() { });
    }

    @Override public void cerrarSesion() { }

    @Override public CompletableFuture<Agenda> agenda(LocalDate fecha) {
        return ejemplo("/agenda", "get", "200", fecha.getDayOfWeek().getValue() == 7 ? "agenda_domingo" : "agenda",
                new TypeReference<>() { });
    }

    @Override public CompletableFuture<ListaReservas> reservas(FiltroReservas f) {
        return ejemplo("/reservas", "get", "200", f.q() != null && !f.q().isBlank() ? "reservas_busqueda" : "reservas_dia",
                new TypeReference<>() { });
    }

    @Override public CompletableFuture<Reserva> reserva(int id) {
        return ejemplo("/reservas/{id}", "get", "200", "reserva_detalle", new TypeReference<>() { });
    }

    @Override public CompletableFuture<Reserva> crearReserva(ReservaPeticion p) {
        return ejemplo("/reservas", "post", "201", "reserva_creada_recepcion", new TypeReference<>() { });
    }

    @Override public CompletableFuture<Reserva> cancelarReserva(int id) {
        return ejemplo("/reservas/{id}/cancelar", "post", "200", "reserva_cancelada", new TypeReference<>() { });
    }

    @Override public CompletableFuture<Reserva> gestionarReserva(int id, GestionReservaPeticion p) { return noDisponible(); }
    @Override public CompletableFuture<Reserva> reasignarReserva(int id, ReasignacionPeticion p) { return noDisponible(); }

    @Override public CompletableFuture<Disponibilidad> disponibilidad(int servicioId, int barberoId, LocalDate fecha) {
        return ejemplo("/disponibilidad", "get", "200", barberoId == 2 ? "disp_ruben" : "disp_carlos", new TypeReference<>() { });
    }

    @Override public CompletableFuture<DisponibilidadBarberos> barberosDisponibles(int servicioId, LocalDate fecha) {
        return ejemplo("/disponibilidad/barberos", "get", "200", "disp_barberos", new TypeReference<>() { });
    }

    @Override public CompletableFuture<List<Servicio>> servicios(boolean incluirInactivos) {
        return ejemplo("/servicios", "get", "200", incluirInactivos ? "servicios_todos" : "servicios", new TypeReference<>() { });
    }

    @Override public CompletableFuture<Servicio> crearServicio(ServicioPeticion p) { return noDisponible(); }
    @Override public CompletableFuture<Servicio> modificarServicio(int id, ServicioPeticion p) { return noDisponible(); }
    @Override public CompletableFuture<Servicio> estadoServicio(int id, boolean activo) { return noDisponible(); }

    @Override public CompletableFuture<List<Barbero>> barberos(boolean incluirInactivos) {
        return ejemplo("/barberos", "get", "200", incluirInactivos ? "barberos_todos" : "barberos", new TypeReference<>() { });
    }

    @Override public CompletableFuture<Barbero> crearBarbero(BarberoPeticion p) { return noDisponible(); }
    @Override public CompletableFuture<Barbero> modificarBarbero(int id, BarberoPeticion p) { return noDisponible(); }
    @Override public CompletableFuture<Barbero> estadoBarbero(int id, boolean activo) { return noDisponible(); }
    @Override public CompletableFuture<Barbero> subirFotoBarbero(int id, Path imagen) { return noDisponible(); }

    @Override public CompletableFuture<JornadaSemanal> jornada(int id) {
        return ejemplo("/barberos/{id}/horario", "get", "200", "jornada", new TypeReference<>() { });
    }

    @Override public CompletableFuture<JornadaSemanal> cambiarJornada(int id, List<JornadaDia> dias) { return noDisponible(); }

    @Override public CompletableFuture<List<Ausencia>> ausencias(int id) {
        return ejemplo("/barberos/{id}/ausencias", "get", "200", "ausencias", new TypeReference<>() { });
    }

    @Override public CompletableFuture<Ausencia> crearAusencia(int id, AusenciaPeticion p) { return noDisponible(); }
    @Override public CompletableFuture<Void> borrarAusencia(int id, int idAusencia) { return noDisponible(); }

    @Override public CompletableFuture<Barberia> barberia() {
        return ejemplo("/barberia", "get", "200", "barberia", new TypeReference<>() { });
    }

    @Override public CompletableFuture<Barberia> cambiarHorario(List<DiaHorario> dias) { return noDisponible(); }

    @Override public CompletableFuture<List<DiaEspecial>> diasEspeciales(LocalDate desde, LocalDate hasta) {
        return ejemplo("/barberia/dias-especiales", "get", "200", "dias_especiales", new TypeReference<>() { });
    }

    @Override public CompletableFuture<DiaEspecial> crearDiaEspecial(DiaEspecialPeticion p) { return noDisponible(); }
    @Override public CompletableFuture<Void> borrarDiaEspecial(int id) { return noDisponible(); }

    @Override public CompletableFuture<List<Cliente>> clientes(String q) {
        return ejemplo("/clientes", "get", "200", "clientes", new TypeReference<>() { });
    }

    @Override public CompletableFuture<Cliente> crearCliente(NuevoClientePeticion p) { return noDisponible(); }

    @Override public String urlImagen(String ruta) { return null; }
}
