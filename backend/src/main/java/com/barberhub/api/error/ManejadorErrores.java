package com.barberhub.api.error;

import com.barberhub.api.dto.ComunDto.DetalleError;
import com.barberhub.api.dto.ComunDto.ErrorCuerpo;
import com.barberhub.api.dto.ComunDto.ErrorRespuesta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

/**
 * Gestión centralizada de errores: todas las respuestas de error tienen el
 * formato del contrato {"error": {"codigo", "mensaje", "detalles"}}.
 */
@RestControllerAdvice
public class ManejadorErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorRespuesta> api(ApiException e) {
        return respuesta(e.estado(), e.codigo(), e.getMessage(), e.detalles());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorRespuesta> validacion(MethodArgumentNotValidException e) {
        List<DetalleError> detalles = e.getBindingResult().getFieldErrors().stream()
                .map(f -> new DetalleError(f.getField(), f.getDefaultMessage()))
                .toList();
        return respuesta(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS", "Revisa los datos del formulario", detalles);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorRespuesta> validacionParametros(HandlerMethodValidationException e) {
        List<DetalleError> detalles = e.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream()
                        .map(err -> new DetalleError(r.getMethodParameter().getParameterName(), err.getDefaultMessage())))
                .toList();
        return respuesta(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS", "Parámetros no válidos", detalles);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class})
    public ResponseEntity<ErrorRespuesta> parametro(Exception e) {
        String campo = switch (e) {
            case MethodArgumentTypeMismatchException m -> m.getName();
            case MissingServletRequestParameterException m -> m.getParameterName();
            case MissingServletRequestPartException m -> m.getRequestPartName();
            default -> null;
        };
        return respuesta(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS", "Parámetro ausente o con formato incorrecto",
                List.of(new DetalleError(campo, "Valor ausente o con formato incorrecto")));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorRespuesta> cuerpo(HttpMessageNotReadableException e) {
        return respuesta(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS",
                "El cuerpo de la petición no es un JSON válido (fechas AAAA-MM-DD, horas HH:MM)", List.of());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorRespuesta> subida(MaxUploadSizeExceededException e) {
        return respuesta(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS", "La imagen no puede superar 2 MB", List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorRespuesta> acceso(AccessDeniedException e) {
        return respuesta(HttpStatus.FORBIDDEN, "SIN_PERMISO", "No tienes permiso para esta operación", List.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorRespuesta> recurso(NoResourceFoundException e) {
        return respuesta(HttpStatus.NOT_FOUND, "RECURSO_NO_ENCONTRADO", "El recurso no existe", List.of());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorRespuesta> metodo(HttpRequestMethodNotSupportedException e) {
        return respuesta(HttpStatus.METHOD_NOT_ALLOWED, "METODO_NO_PERMITIDO", "Método HTTP no permitido", List.of());
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorRespuesta> datos(DataAccessException e) {
        var negocio = CodigosError.desdeBaseDeDatos(e);
        if (negocio.isPresent()) {
            return api(negocio.get());
        }
        if (e instanceof DuplicateKeyException) {
            return respuesta(HttpStatus.CONFLICT, "DUPLICADO", "Ya existe un registro con esos datos", List.of());
        }
        log.error("Error de base de datos", e);
        return interno();
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorRespuesta> otro(Exception e) {
        log.error("Error no controlado", e);
        return interno();
    }

    private ResponseEntity<ErrorRespuesta> interno() {
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO",
                "Ha ocurrido un error en el servidor. Inténtalo de nuevo más tarde.", List.of());
    }

    public static ResponseEntity<ErrorRespuesta> respuesta(HttpStatus estado, String codigo, String mensaje,
                                                           List<DetalleError> detalles) {
        return ResponseEntity.status(estado).body(new ErrorRespuesta(new ErrorCuerpo(codigo, mensaje, detalles)));
    }
}
