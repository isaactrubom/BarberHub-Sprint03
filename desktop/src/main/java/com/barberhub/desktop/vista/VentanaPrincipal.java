package com.barberhub.desktop.vista;

import com.barberhub.desktop.Contexto;
import com.barberhub.desktop.Contexto.Prerelleno;
import com.barberhub.desktop.Contexto.Seccion;
import com.barberhub.desktop.modelo.Dto.Reserva;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/** Estructura común: barra lateral (Dashboard · Agenda · Reservas · Servicios · Barberos · Horarios) y contenido. */
public class VentanaPrincipal extends StackPane {

    private final Contexto ctx;
    private final BorderPane marco = new BorderPane();
    private final StackPane area = new StackPane();
    private final VBox toasts = new VBox(10);
    private final StackPane capaPanel = new StackPane();
    private final Map<Seccion, Button> botones = new EnumMap<>(Seccion.class);
    private Node actual;
    private Seccion seccionActual;

    public VentanaPrincipal(Contexto ctx, Runnable alSalir) {
        this.ctx = ctx;
        ctx.configurarNavegacion(this::ir, this::abrirNuevaReserva, this::toast, alSalir);

        VBox lateral = new VBox();
        lateral.getStyleClass().add("sidebar");
        Label logo = Ui.etiqueta("✂", "avatar");
        logo.setMinSize(34, 34);
        HBox marca = new HBox(10, logo, new VBox(Ui.etiqueta("BarberHub", "marca"),
                Ui.etiqueta("Recepción · Navaja Studio", "marca-sub")));
        marca.setAlignment(Pos.CENTER_LEFT);
        lateral.getChildren().addAll(marca, Ui.etiqueta("MENÚ", "menu-titulo"));
        nav(lateral, Seccion.DASHBOARD, "▦", "Dashboard");
        nav(lateral, Seccion.AGENDA, "▤", "Agenda");
        nav(lateral, Seccion.RESERVAS, "☰", "Reservas");
        nav(lateral, Seccion.SERVICIOS, "✂", "Servicios");
        nav(lateral, Seccion.BARBEROS, "☺", "Barberos");
        nav(lateral, Seccion.HORARIOS, "◷", "Horarios y festivos");
        botones.put(Seccion.NUEVA_RESERVA, botones.get(Seccion.RESERVAS));

        var u = ctx.usuario();
        Button salir = Ui.boton("⇥", "icono-boton", () -> {
            if (Ui.confirmar(getScene().getWindow(), "Cerrar sesión", "¿Quieres salir de BarberHub?", "Cerrar sesión", false)) {
                parar();
                ctx.cerrarSesion();
            }
        });
        HBox caja = new HBox(Ui.avatar(u.nombre().substring(0, 1) + u.apellidos().substring(0, 1), 36),
                new VBox(2, Ui.etiqueta(u.nombreCompleto(), "usuario-nombre"), Ui.etiqueta("Recepción", "usuario-rol")),
                Ui.espacio(), salir);
        caja.getStyleClass().add("usuario-caja");
        caja.setAlignment(Pos.CENTER_LEFT);
        lateral.getChildren().addAll(Ui.espacio(), caja);

        VBox centro = new VBox();
        if (ctx.api().esSimulado()) {
            HBox banner = new HBox(new Label("MODO DEMO · datos simulados a partir de los ejemplos del contrato OpenAPI. "
                    + "No hay conexión con el servidor."));
            banner.getStyleClass().add("banner-demo");
            centro.getChildren().add(banner);
        }
        centro.getChildren().add(area);
        javafx.scene.layout.VBox.setVgrow(area, javafx.scene.layout.Priority.ALWAYS);
        marco.setLeft(lateral);
        marco.setCenter(centro);

        toasts.setAlignment(Pos.BOTTOM_RIGHT);
        toasts.setPickOnBounds(false);
        toasts.setPadding(new Insets(24));
        toasts.setMaxWidth(Double.MAX_VALUE);
        capaPanel.setPickOnBounds(false);
        StackPane.setAlignment(capaPanel, Pos.CENTER_RIGHT);
        getChildren().addAll(marco, capaPanel, toasts);
        ir(Seccion.AGENDA);
    }

    private void nav(VBox lateral, Seccion s, String icono, String texto) {
        Button b = new Button(texto, Ui.etiqueta(icono, "texto-gris"));
        b.getStyleClass().add("nav");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> ir(s));
        botones.put(s, b);
        lateral.getChildren().add(b);
    }

    public Seccion seccionActual() { return seccionActual; }

    public void ir(Seccion s) {
        mostrar(s, switch (s) {
            case DASHBOARD -> new DashboardVista(ctx);
            case AGENDA -> new AgendaVista(ctx, this);
            case RESERVAS -> new ReservasVista(ctx, this);
            case NUEVA_RESERVA -> new NuevaReservaVista(ctx, this, Prerelleno.VACIO);
            case SERVICIOS -> new ServiciosVista(ctx);
            case BARBEROS -> new BarberosVista(ctx);
            case HORARIOS -> new HorariosVista(ctx);
        });
    }

    private void abrirNuevaReserva(Prerelleno p) {
        mostrar(Seccion.NUEVA_RESERVA, new NuevaReservaVista(ctx, this, p));
    }

    private void mostrar(Seccion s, Node vista) {
        cerrarPanel();
        parar();
        botones.values().forEach(b -> b.getStyleClass().remove("activo"));
        botones.get(s).getStyleClass().add("activo");
        area.getChildren().setAll(vista);
        actual = vista;
        seccionActual = s;
        if (vista instanceof Ciclo c) c.alMostrar();
    }

    private void parar() {
        if (actual instanceof Ciclo c) c.alOcultar();
    }

    /** Muestra la agenda de un día (por ejemplo, tras crear una reserva) resaltando una reserva. */
    public void verEnAgenda(Reserva r) {
        AgendaVista v = new AgendaVista(ctx, this);
        v.vm().fecha.set(r.fecha());
        v.vm().marcarNueva(r.id());
        mostrar(Seccion.AGENDA, v);
    }

    public void verAgendaDia(java.time.LocalDate dia) {
        AgendaVista v = new AgendaVista(ctx, this);
        v.vm().fecha.set(dia);
        mostrar(Seccion.AGENDA, v);
    }

    public void verAgendaDe(int barberoId) {
        AgendaVista v = new AgendaVista(ctx, this);
        v.vm().barberoFiltro.set(barberoId);
        mostrar(Seccion.AGENDA, v);
    }

    public void buscarReservas(String texto) {
        ReservasVista v = new ReservasVista(ctx, this);
        v.buscar(texto);
        mostrar(Seccion.RESERVAS, v);
    }

    // ---- Panel lateral de detalle (D21) ----
    public void abrirPanel(Node panel) {
        StackPane.setAlignment(panel, Pos.CENTER_RIGHT);
        capaPanel.getChildren().setAll(panel);
    }

    public void cerrarPanel() {
        capaPanel.getChildren().clear();
    }

    public void abrirDetalle(Reserva r, Consumer<Reserva> alCambiar) {
        abrirPanel(new DetalleReservaPanel(ctx, this, r, alCambiar));
    }

    // ---- Avisos (toasts) ----
    public void toast(String titulo, String texto) {
        Label t = Ui.etiqueta(titulo, "toast-titulo");
        Label m = new Label(texto);
        m.setWrapText(true);
        VBox caja = new VBox(4, t, m);
        caja.getStyleClass().add("toast");
        caja.setMaxWidth(380);
        toasts.getChildren().add(caja);
        PauseTransition p = new PauseTransition(Duration.seconds(7));
        p.setOnFinished(e -> toasts.getChildren().remove(caja));
        p.play();
    }
}
