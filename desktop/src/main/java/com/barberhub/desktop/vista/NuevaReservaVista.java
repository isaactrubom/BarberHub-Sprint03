package com.barberhub.desktop.vista;

import com.barberhub.desktop.Contexto;
import com.barberhub.desktop.Contexto.Prerelleno;
import com.barberhub.desktop.estado.EstadoUi;
import com.barberhub.desktop.modelo.Dto.Barbero;
import com.barberhub.desktop.modelo.Dto.BarberoDisponible;
import com.barberhub.desktop.modelo.Dto.Cliente;
import com.barberhub.desktop.modelo.Dto.Disponibilidad;
import com.barberhub.desktop.modelo.Dto.NuevoClientePeticion;
import com.barberhub.desktop.vistamodelo.NuevaReservaVM;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalTime;

/** D31 · Nueva reserva telefónica/presencial, D34 · errores y franja ocupada, D35 · reserva creada. */
public class NuevaReservaVista extends BorderPane implements Ciclo {

    private final Contexto ctx;
    private final VentanaPrincipal ventana;
    private final NuevaReservaVM vm;
    private final Prerelleno prerelleno;
    private final SelectorFranjas franjas = new SelectorFranjas();
    private final Ui.EstadoPane estadoFranjas;
    private final Label cabeceraHoras = Ui.etiqueta("", "texto-gris");

    public NuevaReservaVista(Contexto ctx, VentanaPrincipal ventana, Prerelleno p) {
        this.ctx = ctx;
        this.ventana = ventana;
        this.prerelleno = p;
        this.vm = new NuevaReservaVM(ctx.api());
        estadoFranjas = new Ui.EstadoPane(vm::recargarDisponibilidad);

        HBox cabecera = new HBox(new VBox(4, Ui.etiqueta("Nueva reserva", "titulo"),
                Ui.etiqueta("Registro de una reserva telefónica o presencial", "subtitulo")));
        cabecera.getStyleClass().add("cabecera");

        // --- Datos de la reserva
        ToggleGroup grupo = new ToggleGroup();
        ToggleButton tel = new ToggleButton("✓ Teléfono");
        ToggleButton pres = new ToggleButton("Presencial");
        tel.setToggleGroup(grupo);
        pres.setToggleGroup(grupo);
        tel.setSelected(true);
        grupo.selectedToggleProperty().addListener((o, a, n) -> {
            if (n == null) { a.setSelected(true); return; }
            vm.origen.set(n == tel ? "TELEFONO" : "PRESENCIAL");
            tel.setText((n == tel ? "✓ " : "") + "Teléfono");
            pres.setText((n == pres ? "✓ " : "") + "Presencial");
        });
        HBox segmento = new HBox(tel, pres);
        segmento.getStyleClass().add("segmento");
        segmento.setMaxWidth(260);

        TextField buscarCliente = new TextField();
        buscarCliente.setPromptText("Busca por nombre, apellidos o teléfono…");
        ListView<Cliente> resultados = new ListView<>(vm.resultados);
        resultados.setPrefHeight(150);
        resultados.visibleProperty().bind(javafx.beans.binding.Bindings.isNotEmpty(vm.resultados));
        resultados.managedProperty().bind(resultados.visibleProperty());
        PauseTransition espera = new PauseTransition(Duration.millis(300));
        buscarCliente.textProperty().addListener((o, a, n) -> {
            if (vm.cliente.get() != null && n.equals(vm.cliente.get().toString())) return;
            vm.cliente.set(null);
            espera.setOnFinished(e -> vm.buscarClientes(n));
            espera.playFromStart();
        });
        resultados.setOnMouseClicked(e -> {
            Cliente c = resultados.getSelectionModel().getSelectedItem();
            if (c != null) {
                vm.cliente.set(c);
                buscarCliente.setText(c.toString());
                vm.resultados.clear();
            }
        });
        Button nuevoCliente = Ui.boton("+ Nuevo cliente (sin cuenta en la app)", "enlace", () -> dialogoCliente(buscarCliente));

        ComboBox<com.barberhub.desktop.modelo.Dto.Servicio> servicio = new ComboBox<>(vm.servicios);
        servicio.setPromptText("Elige el servicio");
        servicio.valueProperty().bindBidirectional(vm.servicio);
        ComboBox<Barbero> barbero = new ComboBox<>(vm.barberos);
        barbero.setPromptText("Elige el barbero");
        barbero.valueProperty().bindBidirectional(vm.barbero);
        barbero.setCellFactory(l -> new CeldaBarbero());
        barbero.setButtonCell(new CeldaBarbero());
        vm.libresPorBarbero.addListener((o, a, n) -> {
            barbero.setCellFactory(l -> new CeldaBarbero());
            barbero.setButtonCell(new CeldaBarbero());
        });
        DatePicker fecha = new DatePicker();
        fecha.valueProperty().bindBidirectional(vm.fecha);
        fecha.setDayCellFactory(d -> new javafx.scene.control.DateCell() {
            @Override public void updateItem(LocalDate item, boolean empty) {
                super.updateItem(item, empty);
                setDisable(empty || item.isBefore(LocalDate.now()));
            }
        });
        TextField notas = new TextField();
        notas.setPromptText("Ej.: prefiere degradado bajo");
        notas.textProperty().bindBidirectional(vm.notas);

        VBox datos = new VBox(14, Ui.etiqueta("Datos de la reserva", "tarjeta-titulo"), Ui.campo("Origen", segmento),
                Ui.campo("Cliente", buscarCliente), resultados, nuevoCliente, Ui.campo("Servicio", servicio),
                Ui.campo("Barbero", barbero), Ui.campo("Fecha", fecha), Ui.campo("Notas (opcional)", notas));
        datos.getStyleClass().add("tarjeta");

        // --- Hora y disponibilidad del barbero elegido
        franjas.setPrefWrapLength(330);
        franjas.seleccion.addListener((o, a, n) -> vm.franja.set(n));
        vm.disponibilidad.addListener((o, a, n) -> pintarDisponibilidad());
        VBox horas = new VBox(12, Ui.etiqueta("Hora · disponibilidad", "tarjeta-titulo"), cabeceraHoras, estadoFranjas,
                Ui.aviso("aviso-info", "Misma regla que la app: solo están libres las franjas donde cabe el servicio "
                        + "completo sin solaparse con otra reserva de ESE barbero. Otros barberos pueden estar libres a la misma hora."),
                new HBox(14, Ui.etiqueta("Libre", "chip", "chip-libre"), Ui.etiqueta("Elegida", "chip", "chip-elegida"),
                        Ui.etiqueta("Ocupada / no cabe", "chip", "chip-inactivo")));
        horas.getStyleClass().add("tarjeta");

        GridPane columnas = new GridPane();
        columnas.setHgap(16);
        columnas.add(datos, 0, 0);
        columnas.add(horas, 1, 0);
        var c1 = new javafx.scene.layout.ColumnConstraints();
        c1.setPercentWidth(58);
        var c2 = new javafx.scene.layout.ColumnConstraints();
        c2.setPercentWidth(42);
        columnas.getColumnConstraints().addAll(c1, c2);

        // --- Errores, conflicto y confirmación
        Label error = new Label();
        error.textProperty().bind(vm.error);
        error.setWrapText(true);
        Label alternativas = new Label();
        alternativas.textProperty().bind(vm.alternativas);
        alternativas.setWrapText(true);
        VBox cajaError = new VBox(6, error, alternativas);
        cajaError.getStyleClass().add("aviso-error");
        cajaError.visibleProperty().bind(vm.error.isNotEmpty());
        cajaError.managedProperty().bind(cajaError.visibleProperty());

        Button confirmar = Ui.boton("Confirmar reserva", "boton-primario", () -> vm.confirmar(r -> {
            ctx.toast("Reserva " + (r.origen().equals("TELEFONO") ? "telefónica" : "presencial") + " creada · " + r.codigo(),
                    r.cliente().nombreCompleto() + " · " + r.servicio().nombre() + " · " + r.horaInicio() + "–"
                            + r.horaFin() + " con " + r.barbero().nombreCompleto());
            ventana.verEnAgenda(r);
        }));
        confirmar.disableProperty().bind(vm.puedeConfirmar.not());
        vm.franja.addListener((o, a, n) -> confirmar.setText(n == null ? "Confirmar reserva"
                : "Confirmar reserva · " + n.horaInicio() + "–" + n.horaFin()));
        HBox acciones = new HBox(12, Ui.espacio(), Ui.boton("Cancelar", "boton-secundario", () -> ctx.ir(Contexto.Seccion.AGENDA)),
                confirmar);
        acciones.setAlignment(Pos.CENTER_RIGHT);

        VBox contenido = new VBox(16, cajaError, columnas, acciones);
        contenido.getStyleClass().add("contenido");
        ScrollPane scroll = new ScrollPane(contenido);
        scroll.setFitToWidth(true);
        setTop(cabecera);
        setCenter(scroll);
        pintarDisponibilidad();
    }

    @Override public void alMostrar() {
        vm.cargarCatalogo(prerelleno.barberoId(), prerelleno.fecha(), prerelleno.hora(), e -> vm.error.set(e.mensajeCompleto()));
    }

    private void pintarDisponibilidad() {
        EstadoUi<Disponibilidad> e = vm.disponibilidad.get();
        if (e instanceof EstadoUi.Exito<Disponibilidad> ok) {
            Disponibilidad d = ok.datos();
            franjas.mostrar(d.franjas(), vm.horaPreseleccionada);
            vm.horaPreseleccionada = null;
            String pasadas = d.fecha().equals(LocalDate.now())
                    ? " · Las franjas anteriores a las " + LocalTime.now().withSecond(0).withNano(0) + " ya han pasado." : "";
            cabeceraHoras.setText(Ui.fechaCorta(d.fecha()) + " · " + d.servicio() + " (" + d.duracionMin() + " min) · "
                    + d.barbero() + " · jornada " + d.horaInicio() + "–" + d.horaFin() + pasadas);
            estadoFranjas.mostrar(e, franjas);
        } else {
            estadoFranjas.mostrar(e, null);
        }
    }

    private void dialogoCliente(TextField campoBusqueda) {
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(getScene().getWindow());
        d.setTitle("Nuevo cliente");
        d.setHeaderText("Cliente sin cuenta en la app (reserva por teléfono o en el local)");
        Ui.estilo(d);
        TextField nombre = new TextField(), apellidos = new TextField(), telefono = new TextField(), email = new TextField();
        telefono.setPromptText("600 000 000");
        email.setPromptText("Opcional");
        Label err = Ui.etiqueta("", "texto-error");
        err.setWrapText(true);
        ButtonType crear = new ButtonType("Crear cliente", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, crear);
        d.getDialogPane().setContent(new VBox(10, new HBox(10, Ui.campo("Nombre", nombre), Ui.campo("Apellidos", apellidos)),
                Ui.campo("Teléfono", telefono), Ui.campo("Email", email), err));
        Button b = (Button) d.getDialogPane().lookupButton(crear);
        b.getStyleClass().add("boton-primario");
        b.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            ev.consume();   // el diálogo solo se cierra si la API acepta los datos
            vm.crearCliente(new NuevoClientePeticion(nombre.getText().trim(), apellidos.getText().trim(),
                            telefono.getText().trim(), email.getText().isBlank() ? null : email.getText().trim()),
                    c -> { campoBusqueda.setText(c.toString()); vm.resultados.clear(); d.close(); },
                    e -> err.setText(e.mensajeCompleto()));
        });
        d.showAndWait();
    }

    /** Barbero con el número de horas libres para el servicio ese día. */
    private class CeldaBarbero extends ListCell<Barbero> {
        @Override protected void updateItem(Barbero b, boolean empty) {
            super.updateItem(b, empty);
            if (empty || b == null) { setText(null); return; }
            BarberoDisponible d = vm.libresPorBarbero.get().get(b.id());
            String extra = d == null ? "" : !d.trabaja() ? " · " + Ui.motivoTexto(d.motivo()).toLowerCase(Ui.ES)
                    : " · " + d.franjasLibres() + " horas libres";
            setText(b.nombreCompleto() + (b.especialidad() == null ? "" : " (" + b.especialidad() + ")") + extra);
        }
    }

}
