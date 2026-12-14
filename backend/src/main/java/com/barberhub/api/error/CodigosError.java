package com.barberhub.api.error;

import org.springframework.http.HttpStatus;

import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Traduce los errores de los procedimientos (SIGNAL SQLSTATE '45000' con
 * MESSAGE_TEXT "CODIGO: mensaje") a ApiException con su estado HTTP.
 * La tabla es la misma que documenta el contrato OpenAPI (sección de errores).
 */
public final class CodigosError {

    private static final Pattern FORMATO = Pattern.compile("([A-Z][A-Z_]+): (.+)", Pattern.DOTALL);

    private static final Map<String, HttpStatus> ESTADOS = Map.ofEntries(
            Map.entry("DATOS_NO_VALIDOS", HttpStatus.BAD_REQUEST),
            Map.entry("FECHA_NO_VALIDA", HttpStatus.BAD_REQUEST),
            Map.entry("FECHA_PASADA", HttpStatus.BAD_REQUEST),
            Map.entry("DIA_CERRADO", HttpStatus.BAD_REQUEST),
            Map.entry("FUERA_DE_HORARIO", HttpStatus.BAD_REQUEST),
            Map.entry("HORA_NO_VALIDA", HttpStatus.BAD_REQUEST),
            Map.entry("ORIGEN_NO_VALIDO", HttpStatus.BAD_REQUEST),
            Map.entry("SERVICIO_INACTIVO", HttpStatus.BAD_REQUEST),
            Map.entry("BARBERO_INACTIVO", HttpStatus.BAD_REQUEST),
            Map.entry("BARBERO_NO_DISPONIBLE", HttpStatus.BAD_REQUEST),
            Map.entry("SIN_PERMISO", HttpStatus.FORBIDDEN),
            Map.entry("CLIENTE_BLOQUEADO", HttpStatus.FORBIDDEN),
            Map.entry("CUENTA_BLOQUEADA", HttpStatus.FORBIDDEN),
            Map.entry("SERVICIO_NO_ENCONTRADO", HttpStatus.NOT_FOUND),
            Map.entry("BARBERO_NO_ENCONTRADO", HttpStatus.NOT_FOUND),
            Map.entry("RESERVA_NO_ENCONTRADA", HttpStatus.NOT_FOUND),
            Map.entry("CLIENTE_NO_ENCONTRADO", HttpStatus.NOT_FOUND),
            Map.entry("RECURSO_NO_ENCONTRADO", HttpStatus.NOT_FOUND),
            Map.entry("FRANJA_OCUPADA", HttpStatus.CONFLICT),
            Map.entry("CLIENTE_OCUPADO", HttpStatus.CONFLICT),
            Map.entry("ESTADO_NO_VALIDO", HttpStatus.CONFLICT),
            Map.entry("RESERVA_PASADA", HttpStatus.CONFLICT));

    private CodigosError() {
    }

    /** Busca en la cadena de causas un error de negocio lanzado por la BD. */
    public static Optional<ApiException> desdeBaseDeDatos(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof SQLException sql && "45000".equals(sql.getSQLState())) {
                return Optional.of(desdeMensaje(sql.getMessage()));
            }
        }
        return Optional.empty();
    }

    static ApiException desdeMensaje(String mensaje) {
        Matcher m = FORMATO.matcher(mensaje == null ? "" : mensaje);
        if (m.find()) {
            String codigo = m.group(1);
            return new ApiException(ESTADOS.getOrDefault(codigo, HttpStatus.BAD_REQUEST), codigo, m.group(2).trim());
        }
        return new ApiException(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS", "Operación no válida");
    }
}
