package com.barberhub.api.repositorio;

import com.barberhub.api.dto.BarberoDto.Ausencia;
import com.barberhub.api.dto.BarberoDto.Barbero;
import com.barberhub.api.dto.BarberoDto.JornadaDia;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static com.barberhub.api.repositorio.Formatos.fecha;
import static com.barberhub.api.repositorio.Formatos.hora;
import static com.barberhub.api.repositorio.Formatos.horaLocal;

/** Barberos, su jornada semanal, ausencias y jornada efectiva (sp_jornada_barbero). */
@Repository
public class BarberoRepositorio {

    /** Jornada efectiva de un día: motivo NULL = atiende entre inicio y fin. */
    public record JornadaEfectiva(LocalTime apertura, LocalTime cierre, LocalTime inicio, LocalTime fin,
                                  String motivo) {
        public boolean trabaja() {
            return motivo == null;
        }

        public boolean barberiaAbierta() {
            return !"CERRADO".equals(motivo) && !"FESTIVO".equals(motivo);
        }
    }

    public record BarberoBd(Barbero dto, int idBarberia) {
    }

    private static final RowMapper<BarberoBd> BARBERO = (rs, i) -> new BarberoBd(new Barbero(
            rs.getInt("id_barbero"), rs.getString("nombre"), rs.getString("apellidos"),
            rs.getString("nombre") + " " + rs.getString("apellidos"), rs.getString("foto_url"),
            rs.getString("especialidad"), rs.getBoolean("activo")), rs.getInt("id_barberia"));

    private static final RowMapper<Ausencia> AUSENCIA = (rs, i) -> new Ausencia(rs.getInt("id_ausencia"),
            rs.getInt("id_barbero"), fecha(rs, "fecha_inicio"), fecha(rs, "fecha_fin"), rs.getString("motivo"));

    private final JdbcClient jdbc;

    public BarberoRepositorio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Barbero> listar(int idBarberia, boolean incluirInactivos) {
        return jdbc.sql("""
                        SELECT * FROM barbero WHERE id_barberia = :b AND (activo OR :todos)
                         ORDER BY activo DESC, id_barbero""")
                .param("b", idBarberia).param("todos", incluirInactivos).query(BARBERO).list()
                .stream().map(BarberoBd::dto).toList();
    }

    public Optional<BarberoBd> buscar(int id) {
        return jdbc.sql("SELECT * FROM barbero WHERE id_barbero = :id").param("id", id).query(BARBERO).optional();
    }

    public int insertar(int idBarberia, String nombre, String apellidos, String especialidad, boolean activo) {
        GeneratedKeyHolder clave = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO barbero (id_barberia, nombre, apellidos, especialidad, activo)
                        VALUES (:b, :n, :a, :e, :ac)""")
                .param("b", idBarberia).param("n", nombre).param("a", apellidos).param("e", especialidad)
                .param("ac", activo).update(clave);
        return clave.getKey().intValue();
    }

    public void actualizar(int id, String nombre, String apellidos, String especialidad) {
        jdbc.sql("UPDATE barbero SET nombre = :n, apellidos = :a, especialidad = :e WHERE id_barbero = :id")
                .param("n", nombre).param("a", apellidos).param("e", especialidad).param("id", id).update();
    }

    public void estado(int id, boolean activo) {
        jdbc.sql("UPDATE barbero SET activo = :a WHERE id_barbero = :id").param("a", activo).param("id", id).update();
    }

    public void foto(int id, String url) {
        jdbc.sql("UPDATE barbero SET foto_url = :u WHERE id_barbero = :id").param("u", url).param("id", id).update();
    }

    public List<JornadaDia> jornada(int id) {
        Map<Integer, JornadaDia> filas = jdbc.sql(
                        "SELECT dia_semana, hora_inicio, hora_fin FROM horario_barbero WHERE id_barbero = :id")
                .param("id", id)
                .query((rs, i) -> new JornadaDia(Formatos.DIAS[rs.getInt("dia_semana") - 1], true,
                        hora(rs, "hora_inicio"), hora(rs, "hora_fin")))
                .list().stream().collect(Collectors.toMap(d -> Formatos.numeroDia(d.dia()), d -> d));
        List<JornadaDia> semana = new ArrayList<>();
        for (int d = 1; d <= 7; d++) {
            semana.add(filas.getOrDefault(d, new JornadaDia(Formatos.DIAS[d - 1], false, null, null)));
        }
        return semana;
    }

    public void reemplazarJornada(int id, List<JornadaDia> dias) {
        jdbc.sql("DELETE FROM horario_barbero WHERE id_barbero = :id").param("id", id).update();
        for (JornadaDia d : dias) {
            if (Boolean.TRUE.equals(d.trabaja())) {
                jdbc.sql("""
                                INSERT INTO horario_barbero (id_barbero, dia_semana, hora_inicio, hora_fin)
                                VALUES (:id, :d, :i, :f)""")
                        .param("id", id).param("d", Formatos.numeroDia(d.dia()))
                        .param("i", d.horaInicio()).param("f", d.horaFin()).update();
            }
        }
    }

    public List<Ausencia> ausencias(int id, LocalDate desde) {
        return jdbc.sql("""
                        SELECT * FROM ausencia_barbero WHERE id_barbero = :id AND fecha_fin >= :desde
                         ORDER BY fecha_inicio""")
                .param("id", id).param("desde", desde).query(AUSENCIA).list();
    }

    public Optional<Ausencia> ausencia(int idBarbero, int idAusencia) {
        return jdbc.sql("SELECT * FROM ausencia_barbero WHERE id_barbero = :b AND id_ausencia = :a")
                .param("b", idBarbero).param("a", idAusencia).query(AUSENCIA).optional();
    }

    public int insertarAusencia(int id, LocalDate inicio, LocalDate fin, String motivo) {
        GeneratedKeyHolder clave = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO ausencia_barbero (id_barbero, fecha_inicio, fecha_fin, motivo)
                        VALUES (:id, :i, :f, :m)""")
                .param("id", id).param("i", inicio).param("f", fin).param("m", motivo).update(clave);
        return clave.getKey().intValue();
    }

    public void borrarAusencia(int idAusencia) {
        jdbc.sql("DELETE FROM ausencia_barbero WHERE id_ausencia = :a").param("a", idAusencia).update();
    }

    public JornadaEfectiva jornadaEfectiva(int id, LocalDate fecha) {
        return jdbc.sql("CALL sp_jornada_barbero(:id, :f)").param("id", id).param("f", fecha)
                .query((rs, i) -> new JornadaEfectiva(horaLocal(rs, "hora_apertura"), horaLocal(rs, "hora_cierre"),
                        horaLocal(rs, "hora_inicio"), horaLocal(rs, "hora_fin"), rs.getString("motivo")))
                .single();
    }
}
