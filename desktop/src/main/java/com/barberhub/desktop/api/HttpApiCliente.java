package com.barberhub.desktop.api;

import com.barberhub.desktop.modelo.Dto.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/**
 * Cliente HTTP real (java.net.http, asíncrono) del contrato OpenAPI.
 * - El token JWT solo se guarda en memoria y se borra al cerrar sesión o la app.
 * - Todos los errores se convierten en ApiException con el código del contrato.
 */
public class HttpApiCliente implements ApiCliente {

    public static final ObjectMapper JSON = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private final String base;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private volatile String token;
    private final Consumer<ApiException> alCaducarSesion;

    public HttpApiCliente(String base, Consumer<ApiException> alCaducarSesion) {
        this.base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        this.alCaducarSesion = alCaducarSesion;
    }

    @Override public boolean esSimulado() { return false; }

    // ---- Infraestructura -------------------------------------------------
    private <T> CompletableFuture<T> enviar(String metodo, String ruta, Object cuerpo, TypeReference<T> tipo) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + ruta))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json");
            if (token != null) b.header("Authorization", "Bearer " + token);
            if (cuerpo != null) {
                b.header("Content-Type", "application/json")
                 .method(metodo, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(cuerpo)));
            } else {
                b.method(metodo, HttpRequest.BodyPublishers.noBody());
            }
            return procesar(http.sendAsync(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)), tipo);
        } catch (IOException e) {
            return CompletableFuture.failedFuture(new ApiException(400, "DATOS_NO_VALIDOS", e.getMessage(), List.of()));
        }
    }

    private <T> CompletableFuture<T> procesar(CompletableFuture<HttpResponse<String>> futuro, TypeReference<T> tipo) {
        return futuro.handle((res, error) -> {
            if (error != null) {
                Throwable causa = error instanceof CompletionException ? error.getCause() : error;
                if (causa instanceof ConnectException || causa instanceof HttpConnectTimeoutException
                        || causa instanceof HttpTimeoutException || causa instanceof IOException) {
                    throw ApiException.sinConexion();
                }
                throw new CompletionException(causa);
            }
            try {
                if (res.statusCode() >= 200 && res.statusCode() < 300) {
                    if (tipo == null || res.body() == null || res.body().isBlank()) return null;
                    return JSON.readValue(res.body(), tipo);
                }
                ApiException api = aExcepcion(res);
                if (api.esSesionCaducada() && alCaducarSesion != null) alCaducarSesion.accept(api);
                throw api;
            } catch (IOException e) {
                throw new ApiException(500, "RESPUESTA_NO_VALIDA", "La respuesta del servidor no cumple el contrato", List.of());
            }
        });
    }

    private static ApiException aExcepcion(HttpResponse<String> res) {
        try {
            com.barberhub.desktop.modelo.Dto.Error e = JSON.readValue(res.body(), com.barberhub.desktop.modelo.Dto.Error.class);
            return new ApiException(res.statusCode(), e.error().codigo(), e.error().mensaje(), e.error().detalles());
        } catch (Exception ex) {
            return new ApiException(res.statusCode(), "ERROR_INTERNO", "Error del servidor (" + res.statusCode() + ")", List.of());
        }
    }

    private static String q(Object v) {
        return URLEncoder.encode(String.valueOf(v), StandardCharsets.UTF_8);
    }

    // ---- Auth --------------------------------------------------------------
    @Override
    public CompletableFuture<AuthRespuesta> login(String email, String password) {
        return enviar("POST", "/auth/login", new LoginPeticion(email, password), new TypeReference<AuthRespuesta>() { })
                .thenApply(r -> {
                    if (!"RECEPCION".equals(r.usuario().rol())) {
                        throw new ApiException(403, "SIN_PERMISO",
                                "Esta aplicación es solo para el personal de recepción. Los clientes reservan desde la app móvil.",
                                List.of());
                    }
                    token = r.token();
                    return r;
                });
    }

    @Override public void cerrarSesion() { token = null; }

    // ---- Agenda y reservas -------------------------------------------------
    @Override public CompletableFuture<Agenda> agenda(LocalDate fecha) {
        return enviar("GET", "/agenda?fecha=" + fecha, null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<ListaReservas> reservas(FiltroReservas f) {
        List<String> p = new ArrayList<>();
        if (f.fecha() != null) p.add("fecha=" + f.fecha());
        if (f.desde() != null) p.add("desde=" + f.desde());
        if (f.hasta() != null) p.add("hasta=" + f.hasta());
        if (f.barberoId() != null) p.add("barberoId=" + f.barberoId());
        if (f.q() != null && !f.q().isBlank()) p.add("q=" + q(f.q().trim()));
        if (f.estado() != null) p.add("estado=" + f.estado());
        if (f.codigo() != null && !f.codigo().isBlank()) p.add("codigo=" + q(f.codigo().trim()));
        p.add("limite=" + f.limite());
        p.add("desplazamiento=" + f.desplazamiento());
        return enviar("GET", "/reservas?" + String.join("&", p), null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Reserva> reserva(int id) {
        return enviar("GET", "/reservas/" + id, null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Reserva> crearReserva(ReservaPeticion p) {
        return enviar("POST", "/reservas", p, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Reserva> cancelarReserva(int id) {
        return enviar("POST", "/reservas/" + id + "/cancelar", null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Reserva> gestionarReserva(int id, GestionReservaPeticion p) {
        return enviar("PATCH", "/reservas/" + id, p, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Reserva> reasignarReserva(int id, ReasignacionPeticion p) {
        return enviar("PUT", "/reservas/" + id + "/reasignar", p, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Disponibilidad> disponibilidad(int servicioId, int barberoId, LocalDate fecha) {
        return enviar("GET", "/disponibilidad?servicioId=" + servicioId + "&barberoId=" + barberoId + "&fecha=" + fecha,
                null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<DisponibilidadBarberos> barberosDisponibles(int servicioId, LocalDate fecha) {
        return enviar("GET", "/disponibilidad/barberos?servicioId=" + servicioId + "&fecha=" + fecha, null,
                new TypeReference<>() { });
    }

    // ---- Catálogo ----------------------------------------------------------
    @Override public CompletableFuture<List<Servicio>> servicios(boolean incluirInactivos) {
        return enviar("GET", "/servicios?incluirInactivos=" + incluirInactivos, null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Servicio> crearServicio(ServicioPeticion p) {
        return enviar("POST", "/servicios", p, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Servicio> modificarServicio(int id, ServicioPeticion p) {
        return enviar("PUT", "/servicios/" + id, p, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Servicio> estadoServicio(int id, boolean activo) {
        return enviar("PATCH", "/servicios/" + id + "/estado", new EstadoPeticion(activo), new TypeReference<>() { });
    }

    // ---- Barberos ----------------------------------------------------------
    @Override public CompletableFuture<List<Barbero>> barberos(boolean incluirInactivos) {
        return enviar("GET", "/barberos?incluirInactivos=" + incluirInactivos, null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Barbero> crearBarbero(BarberoPeticion p) {
        return enviar("POST", "/barberos", p, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Barbero> modificarBarbero(int id, BarberoPeticion p) {
        return enviar("PUT", "/barberos/" + id, p, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Barbero> estadoBarbero(int id, boolean activo) {
        return enviar("PATCH", "/barberos/" + id + "/estado", new EstadoPeticion(activo), new TypeReference<>() { });
    }

    @Override public CompletableFuture<Barbero> subirFotoBarbero(int id, Path imagen) {
        try {
            String limite = "----BarberHub" + UUID.randomUUID();
            String tipo = imagen.toString().toLowerCase().endsWith(".png") ? "image/png" : "image/jpeg";
            byte[] cabecera = ("--" + limite + "\r\nContent-Disposition: form-data; name=\"archivo\"; filename=\""
                    + imagen.getFileName() + "\"\r\nContent-Type: " + tipo + "\r\n\r\n").getBytes(StandardCharsets.UTF_8);
            byte[] pie = ("\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8);
            byte[] datos = Files.readAllBytes(imagen);
            byte[] cuerpo = new byte[cabecera.length + datos.length + pie.length];
            System.arraycopy(cabecera, 0, cuerpo, 0, cabecera.length);
            System.arraycopy(datos, 0, cuerpo, cabecera.length, datos.length);
            System.arraycopy(pie, 0, cuerpo, cabecera.length + datos.length, pie.length);
            HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/barberos/" + id + "/foto"))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "multipart/form-data; boundary=" + limite)
                    .PUT(HttpRequest.BodyPublishers.ofByteArray(cuerpo)).build();
            return procesar(http.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)),
                    new TypeReference<>() { });
        } catch (IOException e) {
            return CompletableFuture.failedFuture(new ApiException(400, "DATOS_NO_VALIDOS",
                    "No se puede leer la imagen", List.of()));
        }
    }

    @Override public CompletableFuture<JornadaSemanal> jornada(int id) {
        return enviar("GET", "/barberos/" + id + "/horario", null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<JornadaSemanal> cambiarJornada(int id, List<JornadaDia> dias) {
        return enviar("PUT", "/barberos/" + id + "/horario", new JornadaSemanalPeticion(dias), new TypeReference<>() { });
    }

    @Override public CompletableFuture<List<Ausencia>> ausencias(int id) {
        return enviar("GET", "/barberos/" + id + "/ausencias", null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Ausencia> crearAusencia(int id, AusenciaPeticion p) {
        return enviar("POST", "/barberos/" + id + "/ausencias", p, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Void> borrarAusencia(int id, int idAusencia) {
        return enviar("DELETE", "/barberos/" + id + "/ausencias/" + idAusencia, null, null);
    }

    // ---- Barbería -----------------------------------------------------------
    @Override public CompletableFuture<Barberia> barberia() {
        return enviar("GET", "/barberia", null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Barberia> cambiarHorario(List<DiaHorario> dias) {
        return enviar("PUT", "/barberia/horario", new HorarioSemanalPeticion(dias), new TypeReference<>() { });
    }

    @Override public CompletableFuture<List<DiaEspecial>> diasEspeciales(LocalDate desde, LocalDate hasta) {
        return enviar("GET", "/barberia/dias-especiales?desde=" + desde + "&hasta=" + hasta, null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<DiaEspecial> crearDiaEspecial(DiaEspecialPeticion p) {
        return enviar("POST", "/barberia/dias-especiales", p, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Void> borrarDiaEspecial(int id) {
        return enviar("DELETE", "/barberia/dias-especiales/" + id, null, null);
    }

    // ---- Clientes -----------------------------------------------------------
    @Override public CompletableFuture<List<Cliente>> clientes(String texto) {
        return enviar("GET", "/clientes?q=" + q(texto == null ? "" : texto), null, new TypeReference<>() { });
    }

    @Override public CompletableFuture<Cliente> crearCliente(NuevoClientePeticion p) {
        return enviar("POST", "/clientes", p, new TypeReference<>() { });
    }

    @Override public String urlImagen(String ruta) {
        if (ruta == null) return null;
        return base + ruta;
    }
}
