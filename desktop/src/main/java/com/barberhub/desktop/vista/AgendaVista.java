package com.barberhub.desktop.vista;

import com.barberhub.desktop.Contexto;
import com.barberhub.desktop.Contexto.Prerelleno;
import com.barberhub.desktop.estado.EstadoUi;
import com.barberhub.desktop.modelo.Dto.Agenda;
import com.barberhub.desktop.modelo.Dto.Barbero;
import com.barberhub.desktop.modelo.Dto.ColumnaBarbero;
import com.barberhub.desktop.modelo.Dto.FranjaAgenda;
import com.barberhub.desktop.modelo.Dto.Reserva;
import com.barberhub.desktop.vistamodelo.AgendaVM;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Line;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * D20 · Agenda diaria con una COLUMNA POR BARBERO. Cada reserva se dibuja a su hora y con
 * su duración real; las franjas libres permiten crear una reserva para ese barbero y hora.
 */
public class AgendaVista extends BorderPane implements Ciclo {

    private static final double PX_MIN = 1.6;           // 30 min = 48 px
    private static final double ANCHO_COL = 300;

    private final Contexto ctx;
    private final VentanaPrincipal ventana;
    private final AgendaVM vm;
    private final Label subtitulo = Ui.etiqueta("", "subtitulo");
    private final Label tituloFecha = Ui.etiqueta("", "titulo");
    private final Label actualizada = Ui.etiqueta("", "texto-gris", "texto-peq");
    private final Ui.EstadoPane estadoPane;
    private final ComboBox<Barbero> filtro = new ComboBox<>();
    private final DatePicker selector = new DatePicker();

    public AgendaVista(Contexto ctx, VentanaPrincipal ventana) {
        this.ctx = ctx;
        this.ventana = ventana;
        this.vm = new AgendaVM(ctx.api());
        estadoPane = new Ui.EstadoPane(() -> vm.cargar(false));
        tituloFecha.setStyle("-fx-font-size: 20px;");

        // Cabecera
        HBox cabecera = new HBox(new VBox(4, Ui.etiqueta("Agenda", "titulo"), subtitulo), Ui.espacio(),
                Ui.boton("+  Nueva reserva", "boton-primario",
                        () -> ctx.nuevaReserva(new Prerelleno(vm.barberoFiltro.get(), vm.fecha.get(), null))));
        cabecera.getStyleClass().add("cabecera");
        cabecera.setAlignment(Pos.CENTER_LEFT);

        // Barra de herramientas: fecha, búsqueda por cliente, filtro de barbero
        Button anterior = Ui.boton("‹", "boton-borde", vm::diaAnterior);
        Button siguiente = Ui.boton("›", "boton-borde", vm::diaSiguiente);
        Button hoy = Ui.boton("Hoy", "boton-secundario", () -> vm.irA(LocalDate.now()));
        HBox navFecha = new HBox(10, anterior, tituloFecha, siguiente, hoy);
        navFecha.setAlignment(Pos.CENTER_LEFT);

        TextField buscar = new TextField();
        buscar.setPromptText("Nombre o teléfono…");
        buscar.setPrefWidth(230);
        buscar.setOnAction(e -> ventana.buscarReservas(buscar.getText()));
        selector.setValue(vm.fecha.get());
        selector.setPrefWidth(160);
        selector.valueProperty().addListener((o, a, n) -> { if (n != null) vm.irA(n); });
        filtro.setPromptText("Todos los barberos");
        filtro.setPrefWidth(210);
        filtro.valueProperty().addListener((o, a, n) -> {
            vm.barberoFiltro.set(n == null || n.id() == null ? null : n.id());
        });
        vm.barberoFiltro.addListener((o, a, n) -> pintar());
        HBox herramientas = new HBox(16, navFecha, Ui.espacio(), Ui.campo("Buscar por cliente", buscar),
                Ui.campo("Buscar por fecha", selector), Ui.campo("Barbero", filtro));
        herramientas.setAlignment(Pos.BOTTOM_LEFT);

        HBox leyenda = new HBox(10, Ui.etiqueta("Agenda diaria", "tarjeta-titulo"), Ui.espacio(), actualizada,
                Ui.chip("CONFIRMADA"), Ui.chip("REALIZADA"), Ui.chip("CANCELADA"), Ui.etiqueta("Libre", "chip", "chip-libre"));
        leyenda.setAlignment(Pos.CENTER_LEFT);
        VBox tarjeta = new VBox(12, leyenda, estadoPane);
        tarjeta.getStyleClass().add("tarjeta");
        VBox.setVgrow(estadoPane, Priority.ALWAYS);
        VBox.setVgrow(tarjeta, Priority.ALWAYS);

        VBox contenido = new VBox(16, herramientas, tarjeta);
        contenido.getStyleClass().add("contenido");
        setTop(cabecera);
        setCenter(contenido);

        vm.fecha.addListener((o, a, n) -> { selector.setValue(n); actualizarTitulo(null); });
        vm.estado.addListener((o, a, n) -> pintar());
        vm.actualizada.addListener((o, a, n) -> actualizada.setText("● En directo · actualizado a las "
                + n.toLocalTime().withNano(0)));
        vm.alLlegarNueva(r -> ctx.toast("Nueva reserva desde la app",
                r.cliente().nombreCompleto() + " · " + r.servicio().nombre() + " · " + r.horaInicio()
                        + " con " + r.barbero().nombreCompleto()));
        actualizarTitulo(null);
    }

    public AgendaVM vm() { return vm; }

    @Override public void alMostrar() {
        Ui.ejecutar(ctx.api().barberos(true), lista -> {
            List<Barbero> opciones = new ArrayList<>();
            opciones.add(new Barbero(null, "Todos", "", "Todos los barberos", null, null, true));
            opciones.addAll(lista);
            filtro.getItems().setAll(opciones);
            Integer f = vm.barberoFiltro.get();
            filtro.getSelectionModel().select(opciones.stream().filter(b -> f != null && f.equals(b.id())).findFirst()
                    .orElse(opciones.getFirst()));
        }, e -> { });
        vm.iniciar();
    }

    @Override public void alOcultar() { vm.parar(); }

    private void actualizarTitulo(Agenda a) {
        LocalDate f = vm.fecha.get();
        tituloFecha.setText(Ui.fechaCorta(f) + (f.equals(LocalDate.now()) ? " · hoy" : ""));
        if (a == null) {
            subtitulo.setText(Ui.fechaLarga(f));
        } else if (!a.abierto()) {
            subtitulo.setText(Ui.fechaLarga(f) + " · " + Ui.motivoTexto(a.motivo()));
        } else {
            subtitulo.setText(Ui.fechaLarga(f) + " · " + a.resumen().total() + " reservas · "
                    + a.resumen().canceladas() + (a.resumen().canceladas() == 1 ? " cancelada" : " canceladas"));
        }
    }

    private void pintar() {
        EstadoUi<Agenda> e = vm.estado.get();
        if (e instanceof EstadoUi.Exito<Agenda> ok) {
            actualizarTitulo(ok.datos());
            estadoPane.mostrar(e, rejilla(ok.datos()));
        } else {
            estadoPane.mostrar(e, null);
        }
    }

    private Node rejilla(Agenda a) {
        if (!a.abierto()) {
            VBox cerrado = new VBox(10, Ui.etiqueta("La barbería está cerrada este día", "estado-titulo"),
                    Ui.etiqueta(Ui.motivoTexto(a.motivo()) + ". No se pueden crear reservas.", "texto-gris"));
            cerrado.getStyleClass().add("estado-caja");
            return cerrado;
        }
        LocalTime apertura = LocalTime.parse(a.horaApertura());
        LocalTime cierre = LocalTime.parse(a.horaCierre());
        double alto = Duration.between(apertura, cierre).toMinutes() * PX_MIN;

        // Columna de horas
        Pane horas = new Pane();
        horas.setPrefSize(52, alto);
        for (LocalTime t = apertura; t.isBefore(cierre); t = t.plusMinutes(a.intervaloMin())) {
            Label l = Ui.etiqueta(t.toString(), "agenda-hora");
            l.setLayoutY(y(apertura, t) - 2);
            horas.getChildren().add(l);
        }
        VBox colHoras = new VBox(new Region() {{ setPrefHeight(62); }}, horas);

        HBox columnas = new HBox(12, colHoras);
        boolean hayReservas = false;
        for (ColumnaBarbero c : a.barberos()) {
            if (vm.barberoFiltro.get() != null && !vm.barberoFiltro.get().equals(c.barbero().id())) continue;
            columnas.getChildren().add(columna(a, c, apertura, alto));
            hayReservas |= !c.reservas().isEmpty();
        }
        VBox todo = new VBox(8);
        if (!hayReservas) {
            todo.getChildren().add(Ui.aviso("aviso-info",
                    "Día sin reservas (D26). Pulsa en cualquier franja libre para registrar una reserva telefónica o presencial."));
        }
        todo.getChildren().add(columnas);
        ScrollPane scroll = new ScrollPane(todo);
        scroll.setFitToHeight(false);
        scroll.setPannable(true);
        return scroll;
    }

    private VBox columna(Agenda a, ColumnaBarbero c, LocalTime apertura, double alto) {
        Barbero b = c.barbero();
        Label nombre = Ui.etiqueta(b.nombreCompleto(), "agenda-barbero-nombre");
        Label jornada = Ui.etiqueta(c.trabaja() ? "Jornada " + c.horaInicio() + "–" + c.horaFin()
                : (Boolean.FALSE.equals(b.activo()) ? "Inactivo" : Ui.motivoTexto(c.motivo())), "texto-gris", "texto-peq");
        long citas = c.reservas().stream().filter(r -> !"CANCELADA".equals(r.estado())).count();
        HBox cab = new HBox(10, Ui.avatar(b.iniciales(), 36), new VBox(2, nombre, jornada), Ui.espacio(),
                Ui.etiqueta(citas + (citas == 1 ? " cita" : " citas"), "chip", "chip-realizada"));
        cab.getStyleClass().add("agenda-cabecera-barbero");
        cab.setPrefHeight(54);

        Pane cuerpo = new Pane();
        cuerpo.setPrefSize(ANCHO_COL, alto);
        cuerpo.setMinWidth(ANCHO_COL);
        double alturaFranja = a.intervaloMin() * PX_MIN;

        // Franjas libres o fuera de jornada
        for (FranjaAgenda f : c.franjas()) {
            LocalTime t = LocalTime.parse(f.hora());
            double yy = y(apertura, t);
            Reserva cancelada = c.reservas().stream()
                    .filter(r -> "CANCELADA".equals(r.estado()) && r.horaInicio().equals(f.hora())).findFirst().orElse(null);
            if ("LIBRE".equals(f.estado())) {
                boolean pasada = vm.fecha.get().atTime(t).isBefore(LocalDateTime.now());
                HBox libre = new HBox(6, Ui.etiqueta("Libre", "texto-gris", "texto-peq"));
                libre.setAlignment(Pos.CENTER_LEFT);
                libre.setPadding(new Insets(0, 10, 0, 10));
                libre.getStyleClass().add("franja-libre");
                if (!pasada) {
                    Button anadir = Ui.boton("+ Añadir reserva", "enlace",
                            () -> ctx.nuevaReserva(new Prerelleno(b.id(), vm.fecha.get(), f.hora())));
                    libre.getChildren().add(anadir);
                    libre.setOnMouseClicked(e -> anadir.fire());
                } else {
                    libre.setOpacity(0.55);
                }
                colocar(libre, yy + 2, alturaFranja - 4, cancelada == null ? ANCHO_COL : ANCHO_COL / 2 - 4, 0);
                cuerpo.getChildren().add(libre);
            } else if ("FUERA_DE_JORNADA".equals(f.estado())) {
                Region fuera = new Region();
                fuera.getStyleClass().add("franja-fuera");
                colocar(fuera, yy + 2, alturaFranja - 4, ANCHO_COL, 0);
                cuerpo.getChildren().add(fuera);
            }
            if (cancelada != null) {
                HBox tira = new HBox(new Label("Cancelada · " + cancelada.cliente().nombreCompleto() + " · "
                        + cancelada.servicio().nombre()));
                tira.getStyleClass().add("cancelada-tira");
                tira.setAlignment(Pos.CENTER_LEFT);
                tira.setOnMouseClicked(e -> ventana.abrirDetalle(cancelada, x -> vm.cargar(true)));
                colocar(tira, yy + 2, alturaFranja - 4, ANCHO_COL / 2 - 4, ANCHO_COL / 2 + 4);
                cuerpo.getChildren().add(tira);
            }
        }
        // Reservas activas a su hora y con su duración
        for (Reserva r : c.reservas()) {
            if ("CANCELADA".equals(r.estado())) continue;
            LocalTime ini = LocalTime.parse(r.horaInicio());
            LocalTime fin = LocalTime.parse(r.horaFin());
            Node bloque = bloque(r);
            colocar((Region) bloque, y(apertura, ini) + 2, Duration.between(ini, fin).toMinutes() * PX_MIN - 4, ANCHO_COL, 0);
            cuerpo.getChildren().add(bloque);
        }
        // Línea de "ahora"
        if (vm.fecha.get().equals(LocalDate.now())) {
            LocalTime ahora = LocalTime.now();
            if (!ahora.isBefore(apertura) && ahora.isBefore(apertura.plusMinutes((long) (alto / PX_MIN)))) {
                Line l = new Line(0, y(apertura, ahora), ANCHO_COL, y(apertura, ahora));
                l.getStyleClass().add("ahora-linea");
                cuerpo.getChildren().add(l);
            }
        }
        return new VBox(8, cab, cuerpo);
    }

    private Node bloque(Reserva r) {
        boolean nueva = vm.nuevas.contains(r.id());
        Label hora = Ui.etiqueta(r.horaInicio() + " – " + r.horaFin(), "bloque-hora");
        Label cliente = Ui.etiqueta(r.cliente().nombreCompleto(), "bloque-cliente");
        Label servicio = Ui.etiqueta(r.servicio().nombre() + " · " + r.servicio().duracionMin() + " min", "bloque-servicio");
        HBox linea1 = new HBox(8, hora, cliente);
        if (nueva) linea1.getChildren().add(Ui.etiqueta("NUEVA · DESDE LA APP", "etiqueta-nueva"));
        linea1.getChildren().addAll(Ui.espacio(), Ui.origen(r.origen()));
        linea1.setAlignment(Pos.CENTER_LEFT);
        HBox linea2 = new HBox(8, servicio, Ui.espacio(), Ui.chip(r.estado()));
        linea2.setAlignment(Pos.CENTER_LEFT);
        boolean corta = Duration.between(LocalTime.parse(r.horaInicio()), LocalTime.parse(r.horaFin())).toMinutes() < 30;
        VBox v = corta ? new VBox(linea1) : new VBox(4, linea1, linea2);
        v.getStyleClass().addAll("bloque", nueva ? "bloque-nueva" : "bloque-" + r.estado().toLowerCase());
        v.setOnMouseClicked(e -> ventana.abrirDetalle(r, x -> vm.cargar(true)));
        return v;
    }

    private static double y(LocalTime apertura, LocalTime t) {
        return Duration.between(apertura, t).toMinutes() * PX_MIN;
    }

    private static void colocar(Region n, double y, double alto, double ancho, double x) {
        n.setLayoutX(x);
        n.setLayoutY(y);
        n.setPrefSize(ancho, Math.max(alto, 18));
        n.setMinSize(ancho, Math.max(alto, 18));
        n.setMaxSize(ancho, Math.max(alto, 18));
    }
}
