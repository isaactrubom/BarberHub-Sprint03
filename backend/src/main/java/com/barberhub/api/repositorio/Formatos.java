package com.barberhub.api.repositorio;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Conversión entre los tipos de la BD y los formatos del contrato (fecha AAAA-MM-DD, hora HH:MM). */
public final class Formatos {

    public static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private Formatos() {
    }

    public static String hora(LocalTime t) {
        return t == null ? null : t.format(HH_MM);
    }

    public static String hora(ResultSet rs, String col) throws SQLException {
        Time t = rs.getTime(col);
        return t == null ? null : hora(t.toLocalTime());
    }

    public static LocalTime horaLocal(ResultSet rs, String col) throws SQLException {
        Time t = rs.getTime(col);
        return t == null ? null : t.toLocalTime();
    }

    public static LocalTime parseHora(String hhmm) {
        return hhmm == null ? null : LocalTime.parse(hhmm, HH_MM);
    }

    public static LocalDate fecha(ResultSet rs, String col) throws SQLException {
        Date d = rs.getDate(col);
        return d == null ? null : d.toLocalDate();
    }

    public static OffsetDateTime fechaHora(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        return t == null ? null : t.toLocalDateTime().atZone(ZONA).toOffsetDateTime();
    }

    public static Integer entero(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }

    /** Día de la semana del contrato (LUNES...DOMINGO) a número de la BD (1...7) y al revés. */
    public static final String[] DIAS = {"LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO", "DOMINGO"};

    public static int numeroDia(String dia) {
        for (int i = 0; i < DIAS.length; i++) {
            if (DIAS[i].equals(dia)) return i + 1;
        }
        throw new IllegalArgumentException("Día no válido: " + dia);
    }
}
