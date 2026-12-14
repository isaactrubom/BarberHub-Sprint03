package com.barberhub.desktop.api;

import com.barberhub.desktop.modelo.Dto.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Operaciones del contrato OpenAPI que usa la app de recepción. Todas son asíncronas
 * (CompletableFuture) para no bloquear nunca el hilo de la interfaz.
 * Dos implementaciones: HttpApiCliente (backend real) y MockApiCliente (ejemplos del contrato).
 */
public interface ApiCliente {

    record FiltroReservas(LocalDate fecha, LocalDate desde, LocalDate hasta, Integer barberoId, String q,
                          String estado, String codigo, int limite, int desplazamiento) {
        public static FiltroReservas delDia(LocalDate fecha) {
            return new FiltroReservas(fecha, null, null, null, null, null, null, 200, 0);
        }
    }

    boolean esSimulado();

    CompletableFuture<AuthRespuesta> login(String email, String password);
    void cerrarSesion();

    // Agenda y reservas
    CompletableFuture<Agenda> agenda(LocalDate fecha);
    CompletableFuture<ListaReservas> reservas(FiltroReservas filtro);
    CompletableFuture<Reserva> reserva(int id);
    CompletableFuture<Reserva> crearReserva(ReservaPeticion p);
    CompletableFuture<Reserva> cancelarReserva(int id);
    CompletableFuture<Reserva> gestionarReserva(int id, GestionReservaPeticion p);
    CompletableFuture<Reserva> reasignarReserva(int id, ReasignacionPeticion p);
    CompletableFuture<Disponibilidad> disponibilidad(int servicioId, int barberoId, LocalDate fecha);
    CompletableFuture<DisponibilidadBarberos> barberosDisponibles(int servicioId, LocalDate fecha);

    // Catálogo
    CompletableFuture<List<Servicio>> servicios(boolean incluirInactivos);
    CompletableFuture<Servicio> crearServicio(ServicioPeticion p);
    CompletableFuture<Servicio> modificarServicio(int id, ServicioPeticion p);
    CompletableFuture<Servicio> estadoServicio(int id, boolean activo);

    // Barberos
    CompletableFuture<List<Barbero>> barberos(boolean incluirInactivos);
    CompletableFuture<Barbero> crearBarbero(BarberoPeticion p);
    CompletableFuture<Barbero> modificarBarbero(int id, BarberoPeticion p);
    CompletableFuture<Barbero> estadoBarbero(int id, boolean activo);
    CompletableFuture<Barbero> subirFotoBarbero(int id, Path imagen);
    CompletableFuture<JornadaSemanal> jornada(int id);
    CompletableFuture<JornadaSemanal> cambiarJornada(int id, List<JornadaDia> dias);
    CompletableFuture<List<Ausencia>> ausencias(int id);
    CompletableFuture<Ausencia> crearAusencia(int id, AusenciaPeticion p);
    CompletableFuture<Void> borrarAusencia(int id, int idAusencia);

    // Barbería
    CompletableFuture<Barberia> barberia();
    CompletableFuture<Barberia> cambiarHorario(List<DiaHorario> dias);
    CompletableFuture<List<DiaEspecial>> diasEspeciales(LocalDate desde, LocalDate hasta);
    CompletableFuture<DiaEspecial> crearDiaEspecial(DiaEspecialPeticion p);
    CompletableFuture<Void> borrarDiaEspecial(int id);

    // Clientes
    CompletableFuture<List<Cliente>> clientes(String q);
    CompletableFuture<Cliente> crearCliente(NuevoClientePeticion p);

    /** URL absoluta de una imagen servida por la API (/uploads/...), o null. */
    String urlImagen(String ruta);
}
