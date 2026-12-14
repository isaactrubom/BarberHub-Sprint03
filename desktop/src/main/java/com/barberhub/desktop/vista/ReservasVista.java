package com.barberhub.desktop.vista;

import com.barberhub.desktop.Contexto;
import com.barberhub.desktop.Contexto.Prerelleno;
import com.barberhub.desktop.api.ApiCliente.FiltroReservas;
import com.barberhub.desktop.estado.EstadoUi;
import com.barberhub.desktop.modelo.Dto.Barbero;
import com.barberhub.desktop.modelo.Dto.ListaReservas;
import com.barberhub.desktop.modelo.Dto.Reserva;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/** D30 · Lista de reservas, D32 · búsqueda por cliente y D33 · búsqueda por fecha (también por barbero y estado). */
public class ReservasVista extends BorderPane implements Ciclo {

    private final Contexto ctx;
    private final VentanaPrincipal ventana;
    private final ObjectProperty<EstadoUi<ListaReservas>> estado = new SimpleObjectProperty<>(new EstadoUi.Cargando<>());
    private final TextField texto = new TextField();
    private final DatePicker desde = new DatePicker(), hasta = new DatePicker();
    private final ComboBox<Barbero> barbero = new ComboBox<>();
    private final ComboBox<String> estadoFiltro = new ComboBox<>();
    private final TableView<Reserva> tabla = Tablas.tabla();
    private final Label total = Ui.etiqueta("", "texto-gris");
    private final Ui.EstadoPane panel = new Ui.EstadoPane(this::buscar);

    public ReservasVista(Contexto ctx, VentanaPrincipal ventana) {
        this.ctx = ctx;
        this.ventana = ventana;
        HBox cab = new HBox(new VBox(4, Ui.etiqueta("Reservas", "titulo"),
                Ui.etiqueta("Busca por cliente, fecha, barbero o estado", "subtitulo")), Ui.espacio(),
                Ui.boton("+  Nueva reserva", "boton-primario", () -> ctx.nuevaReserva(Prerelleno.VACIO)));
        cab.getStyleClass().add("cabecera");
        cab.setAlignment(Pos.CENTER_LEFT);

        texto.setPromptText("Nombre, email o teléfono");
        texto.setOnAction(e -> buscar());
        desde.setPromptText("dd/mm/aaaa");
        hasta.setPromptText("dd/mm/aaaa");
        estadoFiltro.getItems().addAll("Todos", "CONFIRMADA", "REALIZADA", "CANCELADA");
        estadoFiltro.getSelectionModel().selectFirst();
        barbero.setPromptText("Todos");
        HBox filtros = new HBox(12, Ui.campo("Cliente", texto), Ui.campo("Desde", desde), Ui.campo("Hasta", hasta),
                Ui.campo("Barbero", barbero), Ui.campo("Estado", estadoFiltro),
                Ui.boton("Buscar", "boton-primario", this::buscar),
                Ui.boton("Limpiar", "boton-secundario", this::limpiar));
        filtros.setAlignment(Pos.BOTTOM_LEFT);
        HBox.setHgrow(filtros.getChildren().getFirst(), Priority.ALWAYS);

        tabla.getColumns().addAll(List.of(
                Tablas.texto("Código", Reserva::codigo, 110),
                Tablas.texto("Fecha", r -> r.fecha().format(Ui.DD_MM_AAAA), 95),
                Tablas.texto("Hora", r -> r.horaInicio() + "–" + r.horaFin(), 95),
                Tablas.texto("Cliente", r -> r.cliente().nombreCompleto(), 150),
                Tablas.texto("Teléfono", r -> r.cliente().telefono() == null ? "—" : r.cliente().telefono(), 110),
                Tablas.texto("Servicio", r -> r.servicio().nombre(), 130),
                Tablas.texto("Barbero", r -> r.barbero().nombreCompleto(), 130),
                Tablas.nodo("Origen", r -> Ui.origen(r.origen()), 95),
                Tablas.nodo("Estado", r -> Ui.chip(r.estado()), 120)));
        tabla.setRowFactory(t -> {
            TableRow<Reserva> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (!fila.isEmpty() && e.getClickCount() == 2) ventana.abrirDetalle(fila.getItem(), x -> buscar());
            });
            return fila;
        });
        estado.addListener((o, a, n) -> {
            if (n instanceof EstadoUi.Exito<ListaReservas> ok) {
                tabla.getItems().setAll(ok.datos().reservas());
                total.setText("Mostrando " + ok.datos().reservas().size() + " de " + ok.datos().total()
                        + " · doble clic para ver el detalle");
            }
            panel.mostrar(n, tabla);
        });
        VBox tarjeta = new VBox(12, filtros, total, panel);
        tarjeta.getStyleClass().add("tarjeta");
        VBox.setVgrow(panel, Priority.ALWAYS);
        VBox contenido = new VBox(tarjeta);
        contenido.getStyleClass().add("contenido");
        VBox.setVgrow(tarjeta, Priority.ALWAYS);
        setTop(cab);
        setCenter(contenido);
    }

    @Override public void alMostrar() {
        Ui.ejecutar(ctx.api().barberos(true), lista -> barbero.getItems().setAll(lista), e -> { });
        if (estado.get() instanceof EstadoUi.Cargando) {
            desde.setValue(java.time.LocalDate.now());
            buscar();
        }
    }

    /** Búsqueda por cliente lanzada desde la agenda. */
    public void buscar(String q) {
        texto.setText(q);
        desde.setValue(null);
        buscar();
    }

    private void limpiar() {
        texto.clear();
        desde.setValue(null);
        hasta.setValue(null);
        barbero.setValue(null);
        estadoFiltro.getSelectionModel().selectFirst();
        buscar();
    }

    private void buscar() {
        estado.set(new EstadoUi.Cargando<>());
        String est = "Todos".equals(estadoFiltro.getValue()) ? null : estadoFiltro.getValue();
        boolean unDia = desde.getValue() != null && desde.getValue().equals(hasta.getValue());
        FiltroReservas f = new FiltroReservas(unDia ? desde.getValue() : null, unDia ? null : desde.getValue(),
                unDia ? null : hasta.getValue(), barbero.getValue() == null ? null : barbero.getValue().id(),
                texto.getText(), est, null, 200, 0);
        Ui.ejecutar(ctx.api().reservas(f), l -> estado.set(l.reservas().isEmpty()
                ? new EstadoUi.Vacio<>("No hay reservas con esos filtros") : new EstadoUi.Exito<>(l)),
                e -> estado.set(Ui.errorUi(e)));
    }
}
