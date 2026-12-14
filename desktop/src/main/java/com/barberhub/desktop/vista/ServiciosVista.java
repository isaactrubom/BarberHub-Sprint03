package com.barberhub.desktop.vista;

import com.barberhub.desktop.Contexto;
import com.barberhub.desktop.api.ApiException;
import com.barberhub.desktop.estado.EstadoUi;
import com.barberhub.desktop.modelo.Dto.Servicio;
import com.barberhub.desktop.modelo.Dto.ServicioPeticion;
import com.barberhub.desktop.vistamodelo.ListaVM;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.List;

/** D40 · Lista de servicios, D41/D42 · crear y editar, D43/D44 · desactivar, D45 · errores, D46 · vacía. */
public class ServiciosVista extends BorderPane implements Ciclo {

    private final Contexto ctx;
    private final CheckBox verInactivos = new CheckBox("Mostrar desactivados");
    private final ListaVM<Servicio> vm;
    private final TableView<Servicio> tabla = Tablas.tabla();

    public ServiciosVista(Contexto ctx) {
        this.ctx = ctx;
        verInactivos.setSelected(true);
        vm = new ListaVM<>(() -> ctx.api().servicios(verInactivos.isSelected()),
                "Todavía no hay servicios en el catálogo. Crea el primero.");
        verInactivos.selectedProperty().addListener((o, a, n) -> vm.cargar());
        HBox cab = new HBox(new VBox(4, Ui.etiqueta("Servicios", "titulo"),
                Ui.etiqueta("Catálogo, precios y duraciones. Los servicios no se borran: se desactivan.", "subtitulo")),
                Ui.espacio(), Ui.boton("+  Nuevo servicio", "boton-primario", () -> editar(null)));
        cab.getStyleClass().add("cabecera");
        cab.setAlignment(Pos.CENTER_LEFT);

        tabla.getColumns().addAll(List.of(
                Tablas.texto("Servicio", Servicio::nombre, 150),
                Tablas.texto("Descripción", Servicio::descripcion, 300),
                Tablas.texto("Duración", s -> s.duracionMin() + " min", 90),
                Tablas.texto("Precio", s -> s.precio().stripTrailingZeros().toPlainString() + " €", 80),
                Tablas.nodo("Estado", s -> Ui.etiqueta(s.activo() ? "● Activo" : "● Desactivado", "chip",
                        s.activo() ? "chip-confirmada" : "chip-inactivo"), 120),
                Tablas.nodo("", s -> new HBox(8, Ui.boton("Editar", "boton-borde", () -> editar(s)),
                        Ui.boton(s.activo() ? "Desactivar" : "Activar", s.activo() ? "enlace" : "boton-secundario",
                                () -> cambiarEstado(s))), 210)));
        tabla.setRowFactory(t -> new TableRow<>() {
            @Override protected void updateItem(Servicio s, boolean empty) {
                super.updateItem(s, empty);
                getStyleClass().remove("fila-inactiva");
                if (!empty && s != null && !s.activo()) getStyleClass().add("fila-inactiva");
            }
        });
        Ui.EstadoPane panel = new Ui.EstadoPane(vm::cargar);
        vm.estado.addListener((o, a, n) -> {
            if (n instanceof EstadoUi.Exito<List<Servicio>> ok) tabla.getItems().setAll(ok.datos());
            panel.mostrar(n, tabla);
        });
        VBox tarjeta = new VBox(12, new HBox(Ui.etiqueta("Catálogo", "tarjeta-titulo"), Ui.espacio(), verInactivos), panel);
        tarjeta.getStyleClass().add("tarjeta");
        VBox.setVgrow(panel, Priority.ALWAYS);
        VBox contenido = new VBox(tarjeta);
        VBox.setVgrow(tarjeta, Priority.ALWAYS);
        contenido.getStyleClass().add("contenido");
        setTop(cab);
        setCenter(contenido);
    }

    @Override public void alMostrar() { vm.cargar(); }

    private void cambiarEstado(Servicio s) {
        boolean desactivar = s.activo();
        if (desactivar && !Ui.confirmar(getScene().getWindow(), "¿Desactivar «" + s.nombre() + "»?",
                "Dejará de aparecer en el catálogo de la app y en las nuevas reservas.\n"
                        + "Las reservas ya hechas con este servicio se mantienen.", "Desactivar", true)) return;
        Ui.ejecutar(ctx.api().estadoServicio(s.id(), !desactivar), r -> {
            ctx.toast(desactivar ? "Servicio desactivado" : "Servicio activado", r.nombre());
            vm.cargar();
        }, e -> Ui.error(getScene().getWindow(), "No se ha podido cambiar el estado", e));
    }

    /** D41/D42: formulario en un diálogo. Los errores de validación de la API se muestran sin cerrarlo (D45). */
    private void editar(Servicio s) {
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(getScene().getWindow());
        d.setTitle(s == null ? "Crear servicio" : "Editar servicio");
        d.setHeaderText(s == null ? "Nuevo servicio" : "Editar · " + s.nombre());
        Ui.estilo(d);
        TextField nombre = new TextField(s == null ? "" : s.nombre());
        TextField desc = new TextField(s == null ? "" : s.descripcion());
        TextField precio = new TextField(s == null ? "" : s.precio().stripTrailingZeros().toPlainString());
        Spinner<Integer> duracion = new Spinner<>(5, 240, s == null ? 30 : s.duracionMin(), 5);
        duracion.setEditable(true);
        Label err = Ui.etiqueta("", "texto-error");
        err.setWrapText(true);
        ButtonType guardar = new ButtonType(s == null ? "Crear servicio" : "Guardar cambios", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, guardar);
        d.getDialogPane().setContent(new VBox(12, Ui.campo("Nombre", nombre), Ui.campo("Descripción", desc),
                new HBox(12, Ui.campo("Precio (€)", precio), Ui.campo("Duración (min)", duracion)),
                Ui.etiqueta("La duración decide qué horas están libres. Las reservas ya hechas no cambian.", "texto-gris", "texto-peq"),
                err));
        d.getDialogPane().setPrefWidth(520);
        Button b = (Button) d.getDialogPane().lookupButton(guardar);
        b.getStyleClass().add("boton-primario");
        b.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            ev.consume();
            BigDecimal p;
            try {
                p = new BigDecimal(precio.getText().trim().replace(",", "."));
            } catch (NumberFormatException ex) {
                err.setText("El precio debe ser un número (por ejemplo 18 o 18,50)");
                return;
            }
            ServicioPeticion pet = new ServicioPeticion(nombre.getText().trim(), desc.getText().trim(), p,
                    duracion.getValue(), s == null ? Boolean.TRUE : s.activo());
            var op = s == null ? ctx.api().crearServicio(pet) : ctx.api().modificarServicio(s.id(), pet);
            Ui.ejecutar(op, r -> {
                d.close();
                ctx.toast(s == null ? "Servicio creado" : "Servicio actualizado", r.toString());
                vm.cargar();
            }, (ApiException e) -> err.setText(e.mensajeCompleto()));
        });
        d.showAndWait();
    }
}
