package com.barberhub.api.seguridad;

/** Datos del usuario autenticado, sacados del JWT. */
public record UsuarioActual(int id, String rol, Integer barberiaId) {

    public static final String CLIENTE = "CLIENTE";
    public static final String RECEPCION = "RECEPCION";

    public boolean esCliente() {
        return CLIENTE.equals(rol);
    }

    public boolean esRecepcion() {
        return RECEPCION.equals(rol);
    }
}
