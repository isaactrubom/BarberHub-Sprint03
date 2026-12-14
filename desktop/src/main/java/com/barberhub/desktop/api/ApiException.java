package com.barberhub.desktop.api;

import com.barberhub.desktop.modelo.Dto.DetalleError;

import java.util.List;

/** Error devuelto por la API (formato del contrato) o fallo de red. */
public class ApiException extends RuntimeException {

    public static final String SIN_CONEXION = "SIN_CONEXION";

    private final int estadoHttp;
    private final String codigo;
    private final List<DetalleError> detalles;

    public ApiException(int estadoHttp, String codigo, String mensaje, List<DetalleError> detalles) {
        super(mensaje);
        this.estadoHttp = estadoHttp;
        this.codigo = codigo;
        this.detalles = detalles == null ? List.of() : detalles;
    }

    public static ApiException sinConexion() {
        return new ApiException(0, SIN_CONEXION,
                "No se puede conectar con el servidor. Comprueba la conexión y que la API esté en marcha.", List.of());
    }

    public int estadoHttp() { return estadoHttp; }
    public String codigo() { return codigo; }
    public List<DetalleError> detalles() { return detalles; }
    public boolean esSinConexion() { return SIN_CONEXION.equals(codigo); }
    public boolean esSesionCaducada() { return estadoHttp == 401 && !"CREDENCIALES_INCORRECTAS".equals(codigo); }

    /** Mensaje + detalles en una sola cadena para mostrar en un aviso. */
    public String mensajeCompleto() {
        StringBuilder sb = new StringBuilder(getMessage());
        for (DetalleError d : detalles) {
            sb.append("\n• ").append(d.mensaje());
        }
        return sb.toString();
    }

    /** Extrae la ApiException de un CompletableFuture fallido. */
    public static ApiException de(Throwable t) {
        while (t != null && !(t instanceof ApiException) && t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        return t instanceof ApiException a ? a
                : new ApiException(500, "ERROR_INTERNO", "Error inesperado: " + (t == null ? "" : t.getMessage()), List.of());
    }
}
