package com.barberhub.desktop.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * DTOs tipados escritos a partir de api/barberhub_openapi.yaml (SDD): un record por esquema,
 * con los mismos nombres de campo. La prueba ContratoDtoTest deserializa todos los ejemplos
 * del contrato en estos records y falla si sobra o falta algún campo.
 */
public final class Dto {
    private Dto() {
    }

    // ---- Comunes
    public record Error(ErrorCuerpo error) { }
    public record ErrorCuerpo(String codigo, String mensaje, List<DetalleError> detalles) { }
    public record DetalleError(String campo, String mensaje) { }
    public record Mensaje(String mensaje) { }
    public record EstadoPeticion(boolean activo) { }

    // ---- Auth / Usuarios
    public record LoginPeticion(String email, String password) { }
    public record AuthRespuesta(String token, String tipo, long expiraEn, Usuario usuario) { }
    public record Usuario(Integer id, String nombre, String apellidos, String email, String telefono,
                          String avatarUrl, String rol, String estado, Integer barberiaId,
                          OffsetDateTime fechaRegistro) {
        public String nombreCompleto() { return nombre + " " + apellidos; }
    }

    // ---- Barbería
    public record DiaHorario(String dia, Boolean abierto, String horaApertura, String horaCierre) { }
    public record Barberia(Integer id, String nombre, String descripcion, String direccion, String telefono,
                           String email, Integer intervaloMin, List<DiaHorario> horario) { }
    public record HorarioSemanalPeticion(List<DiaHorario> dias) { }
    public record DiaEspecial(Integer id, LocalDate fecha, Boolean cerrado, String horaApertura, String horaCierre,
                              String descripcion) { }
    public record DiaEspecialPeticion(LocalDate fecha, boolean cerrado, String horaApertura, String horaCierre,
                                      String descripcion) { }

    // ---- Servicios
    public record Servicio(Integer id, String nombre, String descripcion, BigDecimal precio, Integer duracionMin,
                           Boolean activo) {
        @Override public String toString() {
            return nombre + " · " + duracionMin + " min · " + precio.stripTrailingZeros().toPlainString() + " €";
        }
    }
    public record ServicioPeticion(String nombre, String descripcion, BigDecimal precio, Integer duracionMin,
                                   Boolean activo) { }

    // ---- Barberos
    public record Barbero(Integer id, String nombre, String apellidos, String nombreCompleto, String fotoUrl,
                          String especialidad, Boolean activo) {
        @Override public String toString() { return nombreCompleto; }
        public String iniciales() {
            return (nombre.isEmpty() ? "" : nombre.substring(0, 1)) + (apellidos.isEmpty() ? "" : apellidos.substring(0, 1));
        }
    }
    public record BarberoPeticion(String nombre, String apellidos, String especialidad, Boolean activo) { }
    public record JornadaDia(String dia, Boolean trabaja, String horaInicio, String horaFin) { }
    public record JornadaSemanal(Integer barberoId, List<JornadaDia> dias) { }
    public record JornadaSemanalPeticion(List<JornadaDia> dias) { }
    public record Ausencia(Integer id, Integer barberoId, LocalDate fechaInicio, LocalDate fechaFin, String motivo) { }
    public record AusenciaPeticion(LocalDate fechaInicio, LocalDate fechaFin, String motivo) { }

    // ---- Disponibilidad
    public record Franja(String horaInicio, String horaFin, String estado) { }
    public record Disponibilidad(Integer servicioId, String servicio, Integer duracionMin, Integer barberoId,
                                 String barbero, LocalDate fecha, Boolean abierto, Boolean trabaja, String motivo,
                                 String horaApertura, String horaCierre, String horaInicio, String horaFin,
                                 Integer intervaloMin, List<Franja> franjas) { }
    public record BarberoDisponible(Barbero barbero, Boolean trabaja, String motivo, Integer franjasLibres,
                                    String primeraLibre) { }
    public record DisponibilidadBarberos(Integer servicioId, LocalDate fecha, List<BarberoDisponible> barberos) { }

    // ---- Reservas
    public record ServicioResumen(Integer id, String nombre, Integer duracionMin) { }
    public record BarberoResumen(Integer id, String nombreCompleto, String fotoUrl) { }
    public record ClienteResumen(Integer id, String nombreCompleto, String email, String telefono) { }
    public record CreadorResumen(Integer id, String nombreCompleto, String rol) { }
    public record Reserva(Integer id, String codigo, LocalDate fecha, String horaInicio, String horaFin,
                          String estado, String origen, BigDecimal precio, String observaciones,
                          ServicioResumen servicio, BarberoResumen barbero, ClienteResumen cliente,
                          CreadorResumen creadaPor, OffsetDateTime fechaCreacion, OffsetDateTime fechaCancelacion) { }
    public record ListaReservas(Integer total, Integer limite, Integer desplazamiento, List<Reserva> reservas) { }
    public record ReservaPeticion(int servicioId, int barberoId, LocalDate fecha, String horaInicio,
                                  Integer clienteId, String origen, String observaciones) { }
    public record GestionReservaPeticion(String estado, String observaciones) { }
    public record ReasignacionPeticion(int barberoId, LocalDate fecha, String horaInicio) { }

    // ---- Agenda
    public record Resumen(Integer total, Integer porAtender, Integer realizadas, Integer canceladas) { }
    public record FranjaAgenda(String hora, String estado, Integer reservaId) { }
    public record ColumnaBarbero(Barbero barbero, Boolean trabaja, String motivo, String horaInicio, String horaFin,
                                 List<FranjaAgenda> franjas, List<Reserva> reservas) { }
    public record Agenda(LocalDate fecha, Boolean abierto, String motivo, String horaApertura, String horaCierre,
                         Integer intervaloMin, Resumen resumen, List<ColumnaBarbero> barberos,
                         OffsetDateTime generadaEn) { }

    // ---- Clientes
    public record Cliente(Integer id, String nombre, String apellidos, String email, String telefono,
                          String avatarUrl, String rol, String estado, OffsetDateTime fechaRegistro) {
        @Override public String toString() {
            return nombre + " " + apellidos + (telefono == null ? "" : " · " + telefono);
        }
    }
    public record ClienteDetalle(Integer id, String nombre, String apellidos, String email, String telefono,
                                 String avatarUrl, String rol, String estado, OffsetDateTime fechaRegistro,
                                 Integer totalReservas) { }
    public record NuevoClientePeticion(String nombre, String apellidos, String telefono, String email) { }
}
