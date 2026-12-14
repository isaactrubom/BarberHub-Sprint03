package com.barberhub.api.repositorio;

import com.barberhub.api.dto.BarberiaDto.Barberia;
import com.barberhub.api.dto.BarberiaDto.DiaEspecial;
import com.barberhub.api.dto.BarberiaDto.DiaHorario;
import com.barberhub.api.dto.ServicioDto.Servicio;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static com.barberhub.api.repositorio.Formatos.fecha;
import static com.barberhub.api.repositorio.Formatos.hora;

/** Barbería (datos, horario semanal y días especiales) y catálogo de servicios. */
@Repository
public class CatalogoRepositorio {

    private static final RowMapper<Servicio> SERVICIO = (rs, i) -> new Servicio(rs.getInt("id_servicio"),
            rs.getString("nombre"), rs.getString("descripcion"), rs.getBigDecimal("precio"),
            rs.getInt("duracion_min"), rs.getBoolean("activo"));

    private static final RowMapper<DiaEspecial> DIA_ESPECIAL = (rs, i) -> new DiaEspecial(
            rs.getInt("id_dia_especial"), fecha(rs, "fecha"), rs.getBoolean("cerrado"),
            hora(rs, "hora_apertura"), hora(rs, "hora_cierre"), rs.getString("descripcion"));

    private final JdbcClient jdbc;

    public CatalogoRepositorio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // ---- Barbería -------------------------------------------------------
    public Optional<Barberia> barberia(int id) {
        List<DiaHorario> horario = horario(id);
        return jdbc.sql("SELECT * FROM barberia WHERE id_barberia = :id").param("id", id)
                .query((rs, i) -> new Barberia(rs.getInt("id_barberia"), rs.getString("nombre"),
                        rs.getString("descripcion"), rs.getString("direccion"), rs.getString("telefono"),
                        rs.getString("email"), rs.getInt("intervalo_franja_min"), horario))
                .optional();
    }

    public int intervalo(int idBarberia) {
        return jdbc.sql("SELECT intervalo_franja_min FROM barberia WHERE id_barberia = :id")
                .param("id", idBarberia).query(Integer.class).single();
    }

    /** Siempre 7 días (LUNES...DOMINGO); los que no tienen fila están cerrados. */
    public List<DiaHorario> horario(int idBarberia) {
        Map<Integer, DiaHorario> filas = jdbc.sql(
                        "SELECT dia_semana, hora_apertura, hora_cierre FROM horario_barberia WHERE id_barberia = :id")
                .param("id", idBarberia)
                .query((rs, i) -> new DiaHorario(Formatos.DIAS[rs.getInt("dia_semana") - 1], true,
                        hora(rs, "hora_apertura"), hora(rs, "hora_cierre")))
                .list().stream().collect(Collectors.toMap(d -> Formatos.numeroDia(d.dia()), d -> d));
        List<DiaHorario> semana = new ArrayList<>();
        for (int d = 1; d <= 7; d++) {
            semana.add(filas.getOrDefault(d, new DiaHorario(Formatos.DIAS[d - 1], false, null, null)));
        }
        return semana;
    }

    public void reemplazarHorario(int idBarberia, List<DiaHorario> dias) {
        jdbc.sql("DELETE FROM horario_barberia WHERE id_barberia = :id").param("id", idBarberia).update();
        for (DiaHorario d : dias) {
            if (Boolean.TRUE.equals(d.abierto())) {
                jdbc.sql("""
                                INSERT INTO horario_barberia (id_barberia, dia_semana, hora_apertura, hora_cierre)
                                VALUES (:b, :d, :a, :c)""")
                        .param("b", idBarberia).param("d", Formatos.numeroDia(d.dia()))
                        .param("a", d.horaApertura()).param("c", d.horaCierre()).update();
            }
        }
    }

    public List<DiaEspecial> diasEspeciales(int idBarberia, LocalDate desde, LocalDate hasta) {
        return jdbc.sql("""
                        SELECT * FROM dia_especial
                         WHERE id_barberia = :b AND fecha BETWEEN :desde AND :hasta ORDER BY fecha""")
                .param("b", idBarberia).param("desde", desde).param("hasta", hasta).query(DIA_ESPECIAL).list();
    }

    public Optional<DiaEspecial> diaEspecial(int idBarberia, int id) {
        return jdbc.sql("SELECT * FROM dia_especial WHERE id_barberia = :b AND id_dia_especial = :id")
                .param("b", idBarberia).param("id", id).query(DIA_ESPECIAL).optional();
    }

    public boolean existeDiaEspecial(int idBarberia, LocalDate fecha) {
        return jdbc.sql("SELECT COUNT(*) FROM dia_especial WHERE id_barberia = :b AND fecha = :f")
                .param("b", idBarberia).param("f", fecha).query(Integer.class).single() > 0;
    }

    public int insertarDiaEspecial(int idBarberia, LocalDate fecha, boolean cerrado, LocalTime ap, LocalTime ci,
                                   String descripcion) {
        GeneratedKeyHolder clave = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO dia_especial (id_barberia, fecha, cerrado, hora_apertura, hora_cierre, descripcion)
                        VALUES (:b, :f, :c, :a, :ci, :d)""")
                .param("b", idBarberia).param("f", fecha).param("c", cerrado).param("a", ap).param("ci", ci)
                .param("d", descripcion).update(clave);
        return clave.getKey().intValue();
    }

    public void borrarDiaEspecial(int id) {
        jdbc.sql("DELETE FROM dia_especial WHERE id_dia_especial = :id").param("id", id).update();
    }

    // ---- Servicios ------------------------------------------------------
    public List<Servicio> servicios(int idBarberia, boolean incluirInactivos) {
        return jdbc.sql("""
                        SELECT * FROM servicio WHERE id_barberia = :b AND (activo OR :todos)
                         ORDER BY activo DESC, id_servicio""")
                .param("b", idBarberia).param("todos", incluirInactivos).query(SERVICIO).list();
    }

    public Optional<Servicio> servicio(int id) {
        return jdbc.sql("SELECT * FROM servicio WHERE id_servicio = :id").param("id", id).query(SERVICIO).optional();
    }

    public Optional<Integer> barberiaDeServicio(int id) {
        return jdbc.sql("SELECT id_barberia FROM servicio WHERE id_servicio = :id").param("id", id)
                .query(Integer.class).optional();
    }

    public boolean existeNombreServicio(int idBarberia, String nombre, Integer excluirId) {
        return jdbc.sql("""
                        SELECT COUNT(*) FROM servicio WHERE id_barberia = :b AND nombre = :n AND id_servicio <> :id""")
                .param("b", idBarberia).param("n", nombre).param("id", excluirId == null ? 0 : excluirId)
                .query(Integer.class).single() > 0;
    }

    public int insertarServicio(int idBarberia, String nombre, String descripcion, BigDecimal precio, int duracion,
                                boolean activo) {
        GeneratedKeyHolder clave = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO servicio (id_barberia, nombre, descripcion, precio, duracion_min, activo)
                        VALUES (:b, :n, :d, :p, :du, :a)""")
                .param("b", idBarberia).param("n", nombre).param("d", descripcion).param("p", precio)
                .param("du", duracion).param("a", activo).update(clave);
        return clave.getKey().intValue();
    }

    public void actualizarServicio(int id, String nombre, String descripcion, BigDecimal precio, int duracion,
                                   boolean activo) {
        jdbc.sql("""
                        UPDATE servicio SET nombre = :n, descripcion = :d, precio = :p, duracion_min = :du, activo = :a
                         WHERE id_servicio = :id""")
                .param("n", nombre).param("d", descripcion).param("p", precio).param("du", duracion)
                .param("a", activo).param("id", id).update();
    }

    public void estadoServicio(int id, boolean activo) {
        jdbc.sql("UPDATE servicio SET activo = :a WHERE id_servicio = :id").param("a", activo).param("id", id)
                .update();
    }
}
