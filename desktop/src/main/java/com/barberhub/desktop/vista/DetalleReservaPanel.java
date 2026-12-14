package com.barberhub.desktop.vista;

import com.barberhub.desktop.Contexto;
import com.barberhub.desktop.api.ApiException;
import com.barberhub.desktop.modelo.Dto.Barbero;
import com.barberhub.desktop.modelo.Dto.GestionReservaPeticion;
import com.barberhub.desktop.modelo.Dto.ReasignacionPeticion;
import com.barberhub.desktop.modelo.Dto.Reserva;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/** D21 · Detalle de reserva (panel lateral): asistencia, observaciones, reasignar y cancelar (D23, D24, D25). */
public class DetalleReservaPanel extends VBox {

    private static final DateTimeFormatter CREADA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final Contexto ctx;
    private final VentanaPrincipal ventana;
    private final Consumer<Reserva> alCambiar;
    private final Label aviso = new Label();

    public DetalleReservaPanel(Contexto ctx, VentanaPrincipal ventana, Reserva r, Consumer<Reserva> alCambiar) {
        this.ctx = ctx;
        this.ventana = ventana;
        this.alCambiar = alCambiar;
        getStyleClass().add("panel-lateral");
        setMaxWidth(400);
        pintar(r);
    }

    private void pintar(Reserva r) {
        getChildren().clear();
        Button cerrar = Ui.boton("✕", "boton-borde", ventana::cerrarPanel);
        HBox cab = new HBox(10, new VBox(4, Ui.etiqueta("Reserva " + r.codigo(), "tarjeta-titulo"),
                Ui.etiqueta(Ui.fechaLarga(r.fecha()), "texto-gris")), Ui.espacio(), cerrar);
        cab.setAlignment(Pos.TOP_LEFT);
        VBox filas = new VBox(fila("Estado", Ui.chip(r.estado())),
                fila("Cliente", r.cliente().nombreCompleto()),
                fila("Teléfono", r.cliente().telefono() == null ? "—" : r.cliente().telefono()),
                fila("Email", r.cliente().email() == null ? "Sin cuenta en la app" : r.cliente().email()),
                fila("Servicio", r.servicio().nombre() + " · " + r.servicio().duracionMin() + " min"),
                fila("Barbero", r.barbero().nombreCompleto()),
                fila("Hora", r.horaInicio() + " – " + r.horaFin()),
                fila("Precio", r.precio().stripTrailingZeros().toPlainString() + " €"),
                fila("Origen", Ui.origen(r.origen())),
                fila("Creada por", r.creadaPor().nombreCompleto() + " · " + r.fechaCreacion().format(CREADA)));
        if (r.fechaCancelacion() != null) filas.getChildren().add(fila("Cancelada", r.fechaCancelacion().format(CREADA)));

        TextArea obs = new TextArea(r.observaciones() == null ? "" : r.observaciones());
        obs.setPrefRowCount(2);
        obs.setWrapText(true);
        obs.setPromptText("Notas para el barbero…");
        Button guardarObs = Ui.boton("Guardar notas", "boton-borde", () -> ejecutar(
                ctx.api().gestionarReserva(r.id(), new GestionReservaPeticion(null, obs.getText())), "Notas guardadas"));
        aviso.setWrapText(true);
        aviso.getStyleClass().setAll("texto-error");

        getChildren().addAll(cab, filas, Ui.campo("Observaciones", obs), guardarObs);
        if ("CONFIRMADA".equals(r.estado())) {
            boolean empezada = !r.fecha().atTime(LocalTime.parse(r.horaInicio())).isAfter(LocalDateTime.now());
            Button asistencia = Ui.boton("✓ Confirmar asistencia", "boton-primario", () -> {
                if (Ui.confirmar(getScene().getWindow(), "Confirmar asistencia",
                        r.cliente().nombreCompleto() + " ha venido a su cita de las " + r.horaInicio() + ".",
                        "Marcar como realizada", false)) {
                    ejecutar(ctx.api().gestionarReserva(r.id(), new GestionReservaPeticion("REALIZADA", null)),
                            "Reserva marcada como realizada");
                }
            });
            asistencia.setDisable(!empezada);
            asistencia.setMaxWidth(Double.MAX_VALUE);
            Button reasignar = Ui.boton("Cambiar barbero u hora", "boton-secundario", () -> reasignar(r));
            reasignar.setMaxWidth(Double.MAX_VALUE);
            reasignar.setDisable(empezada);
            Button cancelar = Ui.boton("Cancelar reserva", "boton-peligro", () -> {
                if (Ui.confirmar(getScene().getWindow(), "¿Cancelar la reserva " + r.codigo() + "?",
                        r.cliente().nombreCompleto() + " · " + r.servicio().nombre() + " · " + r.horaInicio()
                                + " con " + r.barbero().nombreCompleto()
                                + ".\nLa franja quedará libre al momento en la agenda y en la app.",
                        "Cancelar reserva", true)) {
                    ejecutar(ctx.api().cancelarReserva(r.id()), "Reserva cancelada · la franja vuelve a estar libre");
                }
            });
            cancelar.setMaxWidth(Double.MAX_VALUE);
            cancelar.setDisable(empezada);
            if (!empezada) getChildren().add(Ui.etiqueta("La asistencia se confirma cuando la cita ha empezado.",
                    "texto-gris", "texto-peq"));
            getChildren().addAll(asistencia, reasignar, cancelar);
        }
        getChildren().add(aviso);
    }

    private void ejecutar(java.util.concurrent.CompletableFuture<Reserva> op, String ok) {
        aviso.setText("");
        Ui.ejecutar(op, nueva -> {
            ctx.toast(ok, nueva.codigo() + " · " + nueva.cliente().nombreCompleto());
            alCambiar.accept(nueva);
            pintar(nueva);
        }, (ApiException e) -> aviso.setText(e.mensajeCompleto()));
    }

    /** Diálogo de reasignación: elige barbero, día y una franja libre (misma regla que al crear). */
    private void reasignar(Reserva r) {
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(getScene().getWindow());
        d.setTitle("Cambiar barbero u hora");
        d.setHeaderText("Reasignar " + r.codigo() + " · " + r.servicio().nombre() + " (" + r.servicio().duracionMin() + " min)");
        Ui.estilo(d);
        ComboBox<Barbero> barbero = new ComboBox<>();
        DatePicker fecha = new DatePicker(r.fecha());
        SelectorFranjas franjas = new SelectorFranjas();
        franjas.setPrefWrapLength(560);
        Label info = Ui.etiqueta("", "texto-gris");
        Runnable recargar = () -> {
            if (barbero.getValue() == null || fecha.getValue() == null) return;
            Ui.ejecutar(ctx.api().disponibilidad(r.servicio().id(), barbero.getValue().id(), fecha.getValue()), disp -> {
                franjas.mostrar(disp.franjas(), null);
                info.setText(disp.trabaja() ? "Jornada " + disp.horaInicio() + "–" + disp.horaFin()
                        : Ui.motivoTexto(disp.motivo()));
            }, e -> info.setText(e.getMessage()));
        };
        barbero.valueProperty().addListener((o, a, n) -> recargar.run());
        fecha.valueProperty().addListener((o, a, n) -> recargar.run());
        Ui.ejecutar(ctx.api().barberos(false), lista -> {
            barbero.getItems().setAll(lista);
            lista.stream().filter(b -> b.id().equals(r.barbero().id())).findFirst().ifPresent(barbero::setValue);
        }, e -> info.setText(e.getMessage()));
        ButtonType guardar = new ButtonType("Reasignar", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, guardar);
        Button bGuardar = (Button) d.getDialogPane().lookupButton(guardar);
        bGuardar.getStyleClass().add("boton-primario");
        bGuardar.disableProperty().bind(franjas.seleccion.isNull());
        d.getDialogPane().setContent(new VBox(12, new HBox(12, Ui.campo("Barbero", barbero), Ui.campo("Fecha", fecha)),
                info, franjas));
        d.getDialogPane().setPrefWidth(640);
        d.showAndWait().filter(b -> b == guardar).ifPresent(b -> ejecutar(ctx.api().reasignarReserva(r.id(),
                new ReasignacionPeticion(barbero.getValue().id(), fecha.getValue(), franjas.seleccion.get().horaInicio())),
                "Reserva reasignada"));
    }

    private static HBox fila(String etiqueta, Object valor) {
        HBox h = new HBox(10, Ui.etiqueta(etiqueta, "texto-gris"), Ui.espacio(),
                valor instanceof javafx.scene.Node n ? n : Ui.etiqueta(String.valueOf(valor), "etiqueta-campo"));
        h.getStyleClass().add("fila-detalle");
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }
}
