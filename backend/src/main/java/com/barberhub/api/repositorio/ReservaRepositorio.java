package com.barberhub.api.repositorio;

import com.barberhub.api.dto.DisponibilidadDto.Franja;
import com.barberhub.api.dto.ReservaDto.BarberoResumen;
import com.barberhub.api.dto.ReservaDto.ClienteResumen;
import com.barberhub.api.dto.ReservaDto.CreadorResumen;
import com.barberhub.api.dto.ReservaDto.Reserva;
import com.barberhub.api.dto.ReservaDto.ServicioResumen;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.barberhub.api.repositorio.Formatos.entero;
import static com.barberhub.api.repositorio.Formatos.fecha;
import static com.barberhub.api.repositorio.Formatos.fechaHora;
import static com.barberhub.api.repositorio.Formatos.hora;

/**
 * Reservas. Crear, cancelar y reasignar se hacen SIEMPRE con los procedimientos
 * almacenados (regla de franjas única y transaccional en la BD); las consultas
 * leen la vista vw_agenda.
 */
@Repository
public class ReservaRepositorio {

    /** Datos internos de una reserva para comprobar permisos. */
    public record Propiedad(int idCliente, int idBarberia, String estado) {
    }

    public record Filtros(LocalDate fecha, LocalDate desde, LocalDate hasta, Integer clienteId, Integer barberoId,
                          String q, String estado, String codigo, int limite, int desplazamiento) {
    }

    public static final RowMapper<Reserva> RESERVA = (rs, i) -> new Reserva(
            rs.getInt("id_reserva"), rs.getString("codigo"), fecha(rs, "fecha"), hora(rs, "hora_inicio"),
            hora(rs, "hora_fin"), rs.getString("estado"), rs.getString("origen"), rs.getBigDecimal("precio"),
            rs.getString("observaciones"),
            new ServicioResumen(rs.getInt("id_servicio"), rs.getString("servicio"), rs.getInt("duracion_min")),
            new BarberoResumen(rs.getInt("id_barbero"), rs.getString("barbero"), rs.getString("barbero_foto_url")),
            new ClienteResumen(rs.getInt("id_cliente"), rs.getString("cliente"), rs.getString("cliente_email"),
                    rs.getString("cliente_telefono")),
            new CreadorResumen(rs.getInt("id_creador"), rs.getString("creador"), rs.getString("rol_creador")),
            fechaHora(rs, "fecha_creacion"), fechaHora(rs, "fecha_cancelacion"));

    private final JdbcClient jdbc;

    public ReservaRepositorio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // ---- Operaciones con procedimiento -------------------------------------
    public Reserva crear(int idCliente, int idServicio, int idBarbero, LocalDate fecha, LocalTime hora,
                         String origen, int idCreador, String observaciones, LocalDateTime ahora) {
        return jdbc.sql("CALL sp_crear_reserva(:cli, :srv, :bar, :f, :h, :o, :cr, :obs, :ahora)")
                .param("cli", idCliente).param("srv", idServicio).param("bar", idBarbero).param("f", fecha)
                .param("h", hora).param("o", origen).param("cr", idCreador).param("obs", observaciones)
                .param("ahora", ahora).query(RESERVA).single();
    }

    public Reserva cancelar(int idReserva, int idUsuario, LocalDateTime ahora) {
        return jdbc.sql("CALL sp_cancelar_reserva(:id, :u, :ahora)")
                .param("id", idReserva).param("u", idUsuario).param("ahora", ahora).query(RESERVA).single();
    }

    public Reserva reasignar(int idReserva, int idBarbero, LocalDate fecha, LocalTime hora, int idUsuario,
                             LocalDateTime ahora) {
        return jdbc.sql("CALL sp_reasignar_reserva(:id, :b, :f, :h, :u, :ahora)")
                .param("id", idReserva).param("b", idBarbero).param("f", fecha).param("h", hora)
                .param("u", idUsuario).param("ahora", ahora).query(RESERVA).single();
    }

    public List<Franja> disponibilidad(int idServicio, int idBarbero, LocalDate fecha, LocalDateTime ahora) {
        return jdbc.sql("CALL sp_disponibilidad(:s, :b, :f, :ahora)")
                .param("s", idServicio).param("b", idBarbero).param("f", fecha).param("ahora", ahora)
                .query((rs, i) -> new Franja(hora(rs, "hora_inicio"), hora(rs, "hora_fin"), rs.getString("estado")))
                .list();
    }

    // ---- Consultas -------------------------------------------------------
    public Optional<Reserva> buscar(int id) {
        return jdbc.sql("SELECT * FROM vw_agenda WHERE id_reserva = :id").param("id", id).query(RESERVA).optional();
    }

    public Optional<Propiedad> propiedad(int id) {
        return jdbc.sql("SELECT id_cliente, id_barberia, estado FROM reserva WHERE id_reserva = :id")
                .param("id", id)
                .query((rs, i) -> new Propiedad(rs.getInt("id_cliente"), rs.getInt("id_barberia"),
                        rs.getString("estado")))
                .optional();
    }

    public List<Reserva> delDia(int idBarberia, LocalDate fecha) {
        return jdbc.sql("""
                        SELECT * FROM vw_agenda WHERE id_barberia = :b AND fecha = :f
                         ORDER BY hora_inicio, id_barbero""")
                .param("b", idBarberia).param("f", fecha).query(RESERVA).list();
    }

    /** Próximas (confirmadas y futuras) o historial (el resto) de un cliente. */
    public List<Reserva> deCliente(int idCliente, boolean proximas, LocalDateTime ahora, int limite, int desplazamiento) {
        String condicion = proximas
                ? "estado = 'CONFIRMADA' AND TIMESTAMP(fecha, hora_fin) > :ahora ORDER BY fecha, hora_inicio"
                : "NOT (estado = 'CONFIRMADA' AND TIMESTAMP(fecha, hora_fin) > :ahora) ORDER BY fecha DESC, hora_inicio DESC";
        return jdbc.sql("SELECT * FROM vw_agenda WHERE id_cliente = :c AND " + condicion
                        + " LIMIT :limite OFFSET :desp")
                .param("c", idCliente).param("ahora", ahora).param("limite", limite).param("desp", desplazamiento)
                .query(RESERVA).list();
    }

    public int contarDeCliente(int idCliente, boolean proximas, LocalDateTime ahora) {
        String condicion = proximas
                ? "estado = 'CONFIRMADA' AND TIMESTAMP(fecha, hora_fin) > :ahora"
                : "NOT (estado = 'CONFIRMADA' AND TIMESTAMP(fecha, hora_fin) > :ahora)";
        return jdbc.sql("SELECT COUNT(*) FROM vw_agenda WHERE id_cliente = :c AND " + condicion)
                .param("c", idCliente).param("ahora", ahora).query(Integer.class).single();
    }

    /** Listado con filtros combinables. El SQL se compone solo con fragmentos fijos; los valores van como parámetros. */
    public List<Reserva> listar(int idBarberia, Filtros f) {
        Map<String, Object> p = new LinkedHashMap<>();
        String where = where(idBarberia, f, p);
        p.put("limite", f.limite());
        p.put("desp", f.desplazamiento());
        return jdbc.sql("SELECT * FROM vw_agenda" + where
                        + " ORDER BY fecha DESC, hora_inicio, id_barbero LIMIT :limite OFFSET :desp")
                .params(p).query(RESERVA).list();
    }

    public int contar(int idBarberia, Filtros f) {
        Map<String, Object> p = new LinkedHashMap<>();
        return jdbc.sql("SELECT COUNT(*) FROM vw_agenda" + where(idBarberia, f, p)).params(p)
                .query(Integer.class).single();
    }

    private static String where(int idBarberia, Filtros f, Map<String, Object> p) {
        List<String> c = new ArrayList<>();
        c.add("id_barberia = :b");
        p.put("b", idBarberia);
        if (f.fecha() != null) { c.add("fecha = :fecha"); p.put("fecha", f.fecha()); }
        if (f.desde() != null) { c.add("fecha >= :desde"); p.put("desde", f.desde()); }
        if (f.hasta() != null) { c.add("fecha <= :hasta"); p.put("hasta", f.hasta()); }
        if (f.clienteId() != null) { c.add("id_cliente = :cli"); p.put("cli", f.clienteId()); }
        if (f.barberoId() != null) { c.add("id_barbero = :bar"); p.put("bar", f.barberoId()); }
        if (f.estado() != null) { c.add("estado = :estado"); p.put("estado", f.estado()); }
        if (f.codigo() != null) { c.add("codigo = :codigo"); p.put("codigo", f.codigo()); }
        if (f.q() != null && !f.q().isBlank()) {
            c.add("(cliente LIKE :q OR cliente_email LIKE :q OR REPLACE(cliente_telefono, ' ', '') LIKE :qtel)");
            p.put("q", "%" + f.q().trim() + "%");
            p.put("qtel", "%" + f.q().replace(" ", "") + "%");
        }
        return " WHERE " + String.join(" AND ", c);
    }

    public void gestionar(int id, boolean marcarRealizada, String observaciones, boolean cambiarObservaciones) {
        if (marcarRealizada) {
            jdbc.sql("UPDATE reserva SET estado = 'REALIZADA' WHERE id_reserva = :id").param("id", id).update();
        }
        if (cambiarObservaciones) {
            jdbc.sql("UPDATE reserva SET observaciones = :o WHERE id_reserva = :id")
                    .param("o", observaciones).param("id", id).update();
        }
    }

    /** Reserva activa del barbero que choca con la franja pedida (para explicar el conflicto). */
    public Optional<Reserva> solapada(int idBarbero, LocalDate fecha, LocalTime inicio, LocalTime fin, Integer excluir) {
        return jdbc.sql("""
                        SELECT * FROM vw_agenda
                         WHERE id_barbero = :b AND fecha = :f AND estado <> 'CANCELADA' AND id_reserva <> :ex
                           AND hora_inicio < :fin AND hora_fin > :ini
                         ORDER BY hora_inicio LIMIT 1""")
                .param("b", idBarbero).param("f", fecha).param("ini", inicio).param("fin", fin)
                .param("ex", excluir == null ? 0 : excluir).query(RESERVA).optional();
    }

    /** Reservas confirmadas futuras de un barbero (para no dejar citas huérfanas al cambiar su jornada). */
    public List<Reserva> futurasDeBarbero(int idBarbero, LocalDateTime ahora) {
        return jdbc.sql("""
                        SELECT * FROM vw_agenda
                         WHERE id_barbero = :b AND estado = 'CONFIRMADA' AND TIMESTAMP(fecha, hora_inicio) > :ahora
                         ORDER BY fecha, hora_inicio""")
                .param("b", idBarbero).param("ahora", ahora).query(RESERVA).list();
    }

    public List<Reserva> futurasDeBarberia(int idBarberia, LocalDate fecha, LocalDateTime ahora) {
        return jdbc.sql("""
                        SELECT * FROM vw_agenda
                         WHERE id_barberia = :b AND fecha = :f AND estado = 'CONFIRMADA'
                           AND TIMESTAMP(fecha, hora_inicio) > :ahora
                         ORDER BY hora_inicio""")
                .param("b", idBarberia).param("f", fecha).param("ahora", ahora).query(RESERVA).list();
    }

    public Integer barberiaDeBarbero(int idBarbero) {
        return jdbc.sql("SELECT id_barberia FROM barbero WHERE id_barbero = :b").param("b", idBarbero)
                .query((rs, i) -> entero(rs, "id_barberia")).optional().orElse(null);
    }
}
