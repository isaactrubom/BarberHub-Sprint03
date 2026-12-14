package com.barberhub.desktop;

import com.barberhub.desktop.api.ApiCliente;
import com.barberhub.desktop.modelo.Dto.Usuario;

import java.time.LocalDate;
import java.util.function.Consumer;

/** Estado compartido de la sesión y navegación (lo reciben todas las vistas). */
public final class Contexto {

    public enum Seccion { DASHBOARD, AGENDA, RESERVAS, NUEVA_RESERVA, SERVICIOS, BARBEROS, HORARIOS }

    /** Datos con los que se abre "Nueva reserva" desde una franja libre de la agenda. */
    public record Prerelleno(Integer barberoId, LocalDate fecha, String hora) {
        public static final Prerelleno VACIO = new Prerelleno(null, null, null);
    }

    private final ApiCliente api;
    private Usuario usuario;
    private Consumer<Seccion> navegador = s -> { };
    private Consumer<Prerelleno> abrirNuevaReserva = p -> { };
    private Avisos avisos = (titulo, texto) -> { };
    private Runnable cerrarSesion = () -> { };

    public interface Avisos {
        void toast(String titulo, String texto);
    }

    public Contexto(ApiCliente api) {
        this.api = api;
    }

    public ApiCliente api() { return api; }
    public Usuario usuario() { return usuario; }
    public void usuario(Usuario u) { this.usuario = u; }

    public void configurarNavegacion(Consumer<Seccion> navegador, Consumer<Prerelleno> nuevaReserva, Avisos avisos,
                                     Runnable cerrarSesion) {
        this.navegador = navegador;
        this.abrirNuevaReserva = nuevaReserva;
        this.avisos = avisos;
        this.cerrarSesion = cerrarSesion;
    }

    public void ir(Seccion s) { navegador.accept(s); }
    public void nuevaReserva(Prerelleno p) { abrirNuevaReserva.accept(p); }
    public void toast(String titulo, String texto) { avisos.toast(titulo, texto); }
    public void cerrarSesion() { cerrarSesion.run(); }
}
