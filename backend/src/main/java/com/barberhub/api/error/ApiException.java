package com.barberhub.api.error;

import com.barberhub.api.dto.ComunDto.DetalleError;
import org.springframework.http.HttpStatus;

import java.util.List;

/** Error de negocio con código estable (lo interpretan las apps) y estado HTTP. */
public class ApiException extends RuntimeException {

    private final HttpStatus estado;
    private final String codigo;
    private final List<DetalleError> detalles;

    public ApiException(HttpStatus estado, String codigo, String mensaje) {
        this(estado, codigo, mensaje, List.of());
    }

    public ApiException(HttpStatus estado, String codigo, String mensaje, List<DetalleError> detalles) {
        super(mensaje);
        this.estado = estado;
        this.codigo = codigo;
        this.detalles = detalles == null ? List.of() : detalles;
    }

    public ApiException conDetalles(List<DetalleError> nuevos) {
        return new ApiException(estado, codigo, getMessage(), nuevos);
    }

    public HttpStatus estado() { return estado; }
    public String codigo() { return codigo; }
    public List<DetalleError> detalles() { return detalles; }

    public static ApiException noEncontrado(String codigo, String mensaje) {
        return new ApiException(HttpStatus.NOT_FOUND, codigo, mensaje);
    }

    public static ApiException sinPermiso(String mensaje) {
        return new ApiException(HttpStatus.FORBIDDEN, "SIN_PERMISO", mensaje);
    }

    public static ApiException datosNoValidos(String mensaje, List<DetalleError> detalles) {
        return new ApiException(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS", mensaje, detalles);
    }

    public static ApiException conflicto(String codigo, String mensaje) {
        return new ApiException(HttpStatus.CONFLICT, codigo, mensaje);
    }
}
