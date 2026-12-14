package com.barberhub.desktop.estado;

/**
 * Los 4 estados que la guía exige en toda pantalla que consume la API:
 * cargando, éxito (con datos), error (red, servidor o validación) y vacío.
 */
public sealed interface EstadoUi<T> {
    record Cargando<T>() implements EstadoUi<T> { }
    record Exito<T>(T datos) implements EstadoUi<T> { }
    record Error<T>(String titulo, String mensaje, boolean sinConexion) implements EstadoUi<T> { }
    record Vacio<T>(String mensaje) implements EstadoUi<T> { }
}
