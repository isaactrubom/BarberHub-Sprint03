package com.barberhub.desktop.vista;

import com.barberhub.desktop.Contexto;
import com.barberhub.desktop.api.ApiException;
import com.barberhub.desktop.estado.EstadoUi;
import com.barberhub.desktop.modelo.Dto.Ausencia;
import com.barberhub.desktop.modelo.Dto.AusenciaPeticion;
import com.barberhub.desktop.modelo.Dto.Barbero;
import com.barberhub.desktop.modelo.Dto.BarberoPeticion;
import com.barberhub.desktop.modelo.Dto.JornadaDia;
import com.barberhub.desktop.vistamodelo.ListaVM;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Gestión de barberos: listado, alta, modificación, activar/desactivar, foto, jornada, ausencias y agenda individual. */
public class BarberosVista extends BorderPane implements Ciclo {

    private final Contexto ctx;
    private final ListaVM<Barbero> vm;
    private final ListView<Barbero> lista = new ListView<>();
    private final StackPane detalle = new StackPane();

    public BarberosVista(Contexto ctx) {
        this.ctx = ctx;
        vm = new ListaVM<>(() -> ctx.api().barberos(true), "Todavía no hay barberos. Da de alta el primero.");
        HBox cab = new HBox(new VBox(4, Ui.etiqueta("Barberos", "titulo"),
                Ui.etiqueta("Cada barbero tiene su propia agenda, jornada y ausencias", "subtitulo")), Ui.espacio(),
                Ui.boton("+  Nuevo barbero", "boton-primario", () -> mostrarFicha(null)));
        cab.getStyleClass().add("cabecera");
        cab.setAlignment(Pos.CENTER_LEFT);

        lista.setCellFactory(l -> new ListCell<>() {
            @Override protected void updateItem(Barbero b, boolean empty) {
                super.updateItem(b, empty);
                if (empty || b == null) { setGraphic(null); return; }
                HBox h = new HBox(10, foto(b, 38), new VBox(2, Ui.etiqueta(b.nombreCompleto(), "etiqueta-campo"),
                        Ui.etiqueta(b.especialidad() == null ? "—" : b.especialidad(), "texto-gris", "texto-peq")),
                        Ui.espacio(), Ui.etiqueta(b.activo() ? "Activo" : "Inactivo", "chip",
                        b.activo() ? "chip-confirmada" : "chip-inactivo"));
                h.setAlignment(Pos.CENTER_LEFT);
                setGraphic(h);
            }
        });
        lista.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> { if (n != null) mostrarFicha(n); });
        Ui.EstadoPane panel = new Ui.EstadoPane(vm::cargar);
        vm.estado.addListener((o, a, n) -> {
            if (n instanceof EstadoUi.Exito<List<Barbero>> ok) {
                Integer sel = lista.getSelectionModel().getSelectedItem() == null ? null
                        : lista.getSelectionModel().getSelectedItem().id();
                lista.getItems().setAll(ok.datos());
                ok.datos().stream().filter(b -> b.id().equals(sel)).findFirst()
                        .ifPresentOrElse(b -> lista.getSelectionModel().select(b), () -> lista.getSelectionModel().selectFirst());
            }
            panel.mostrar(n, lista);
        });
        VBox izq = new VBox(10, Ui.etiqueta("Equipo", "tarjeta-titulo"), panel);
        izq.getStyleClass().add("tarjeta");
        izq.setPrefWidth(360);
        VBox.setVgrow(panel, Priority.ALWAYS);
        detalle.getStyleClass().add("tarjeta");
        HBox.setHgrow(detalle, Priority.ALWAYS);
        HBox contenido = new HBox(16, izq, detalle);
        contenido.getStyleClass().add("contenido");
        setTop(cab);
        setCenter(contenido);
    }

    @Override public void alMostrar() { vm.cargar(); }

    private Node foto(Barbero b, double tam) {
        String url = ctx.api().urlImagen(b.fotoUrl());
        if (url == null) return Ui.avatar(b.iniciales(), tam);
        ImageView iv = new ImageView(new Image(url, tam, tam, true, true, true));
        iv.setClip(new Circle(tam / 2, tam / 2, tam / 2));
        return iv;
    }

    private void mostrarFicha(Barbero b) {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().add(new Tab("Datos", datos(b)));
        if (b != null) {
            tabs.getTabs().add(new Tab("Jornada semanal", jornada(b)));
            tabs.getTabs().add(new Tab("Ausencias y vacaciones", ausencias(b)));
        }
        HBox titulo = new HBox(12);
        titulo.setAlignment(Pos.CENTER_LEFT);
        if (b == null) {
            titulo.getChildren().add(Ui.etiqueta("Nuevo barbero", "tarjeta-titulo"));
        } else {
            Button agenda = Ui.boton("Ver su agenda", "boton-secundario", () -> {
                if (getScene().getRoot() instanceof VentanaPrincipal v) v.verAgendaDe(b.id());
            });
            titulo.getChildren().addAll(foto(b, 48), new VBox(2, Ui.etiqueta(b.nombreCompleto(), "tarjeta-titulo"),
                    Ui.etiqueta(b.especialidad() == null ? "" : b.especialidad(), "texto-gris")), Ui.espacio(), agenda);
        }
        VBox v = new VBox(14, titulo, tabs);
        VBox.setVgrow(tabs, Priority.ALWAYS);
        detalle.getChildren().setAll(v);
    }

    private Node datos(Barbero b) {
        TextField nombre = new TextField(b == null ? "" : b.nombre());
        TextField apellidos = new TextField(b == null ? "" : b.apellidos());
        TextField especialidad = new TextField(b == null || b.especialidad() == null ? "" : b.especialidad());
        especialidad.setPromptText("Ej.: Fades y degradados");
        Label aviso = Ui.etiqueta("", "texto-error");
        aviso.setWrapText(true);
        Button guardar = Ui.boton(b == null ? "Dar de alta" : "Guardar cambios", "boton-primario", () -> {
            BarberoPeticion p = new BarberoPeticion(nombre.getText().trim(), apellidos.getText().trim(),
                    especialidad.getText().trim(), null);
            var op = b == null ? ctx.api().crearBarbero(p) : ctx.api().modificarBarbero(b.id(), p);
            Ui.ejecutar(op, r -> {
                ctx.toast(b == null ? "Barbero dado de alta" : "Barbero actualizado",
                        r.nombreCompleto() + (b == null ? ". Asígnale una jornada para que admita reservas." : ""));
                vm.cargar();
            }, e -> aviso.setText(e.mensajeCompleto()));
        });
        VBox v = new VBox(12, new HBox(12, Ui.campo("Nombre", nombre), Ui.campo("Apellidos", apellidos)),
                Ui.campo("Especialidad", especialidad), guardar);
        if (b != null) {
            Button foto = Ui.boton("Cambiar foto…", "boton-borde", () -> {
                FileChooser fc = new FileChooser();
                fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes (JPG, PNG)", "*.jpg", "*.jpeg", "*.png"));
                File f = fc.showOpenDialog(getScene().getWindow());
                if (f != null) Ui.ejecutar(ctx.api().subirFotoBarbero(b.id(), f.toPath()),
                        r -> { ctx.toast("Foto actualizada", r.nombreCompleto()); vm.cargar(); },
                        e -> aviso.setText(e.mensajeCompleto()));
            });
            Button estado = Ui.boton(b.activo() ? "Desactivar barbero" : "Activar barbero",
                    b.activo() ? "boton-peligro" : "boton-secundario", () -> {
                        if (b.activo() && !Ui.confirmar(getScene().getWindow(), "¿Desactivar a " + b.nombreCompleto() + "?",
                                "No aparecerá en la app ni admitirá reservas nuevas. Si tiene reservas confirmadas "
                                        + "pendientes, antes hay que reasignarlas o cancelarlas.", "Desactivar", true)) return;
                        Ui.ejecutar(ctx.api().estadoBarbero(b.id(), !b.activo()), r -> {
                            ctx.toast(r.activo() ? "Barbero activado" : "Barbero desactivado", r.nombreCompleto());
                            vm.cargar();
                        }, e -> aviso.setText(e.mensajeCompleto()));
                    });
            v.getChildren().addAll(new HBox(10, foto, estado));
        }
        v.getChildren().add(aviso);
        v.setStyle("-fx-padding: 14 0 0 0;");
        return v;
    }

    private Node jornada(Barbero b) {
        List<HorariosVista.FilaHorario> filas = new ArrayList<>();
        GridPane g = new GridPane();
        g.setHgap(14);
        g.setVgap(8);
        for (int i = 0; i < 7; i++) {
            var f = new HorariosVista.FilaHorario(HorariosVista.DIAS[i]);
            filas.add(f);
            g.addRow(i, Ui.etiqueta(Ui.mayus(HorariosVista.DIAS[i].toLowerCase(Ui.ES)), "etiqueta-campo"), f.abierto,
                    f.inicio, Ui.etiqueta("a", "texto-gris"), f.fin);
        }
        Label aviso = new Label();
        aviso.setWrapText(true);
        Ui.ejecutar(ctx.api().jornada(b.id()), j -> {
            for (int i = 0; i < 7; i++) {
                JornadaDia d = j.dias().get(i);
                filas.get(i).mostrar(d.trabaja(), d.horaInicio(), d.horaFin());
            }
        }, e -> aviso.setText(e.mensajeCompleto()));
        Button guardar = Ui.boton("Guardar jornada", "boton-primario", () -> Ui.ejecutar(ctx.api().cambiarJornada(b.id(),
                filas.stream().map(f -> new JornadaDia(f.dia, f.abierto.isSelected(),
                        f.abierto.isSelected() ? f.inicio.getValue() : null,
                        f.abierto.isSelected() ? f.fin.getValue() : null)).toList()), j -> {
            aviso.getStyleClass().setAll("label");
            aviso.setText("Jornada guardada. La disponibilidad de la app ya la tiene en cuenta.");
        }, (ApiException e) -> {
            aviso.getStyleClass().setAll("label", "texto-error");
            aviso.setText(e.mensajeCompleto());
        }));
        VBox v = new VBox(12, Ui.etiqueta("Marca los días que trabaja. Solo se puede reservar dentro de su jornada "
                + "y del horario de la barbería.", "texto-gris"), g, guardar, aviso);
        v.setStyle("-fx-padding: 14 0 0 0;");
        return v;
    }

    private Node ausencias(Barbero b) {
        ListaVM<Ausencia> lvm = new ListaVM<>(() -> ctx.api().ausencias(b.id()), "Sin ausencias registradas");
        var tabla = Tablas.<Ausencia>tabla();
        tabla.getColumns().addAll(List.of(
                Tablas.texto("Desde", a -> a.fechaInicio().format(Ui.DD_MM_AAAA), 110),
                Tablas.texto("Hasta", a -> a.fechaFin().format(Ui.DD_MM_AAAA), 110),
                Tablas.texto("Motivo", Ausencia::motivo, 220),
                Tablas.nodo("", a -> Ui.boton("Eliminar", "enlace", () -> Ui.ejecutar(ctx.api().borrarAusencia(b.id(), a.id()),
                        v -> lvm.cargar(), e -> Ui.error(getScene().getWindow(), "No se ha podido eliminar", e))), 90)));
        Ui.EstadoPane panel = new Ui.EstadoPane(lvm::cargar);
        lvm.estado.addListener((o, a, n) -> {
            if (n instanceof EstadoUi.Exito<List<Ausencia>> ok) tabla.getItems().setAll(ok.datos());
            panel.mostrar(n, tabla);
        });
        DatePicker desde = new DatePicker(LocalDate.now()), hasta = new DatePicker(LocalDate.now());
        TextField motivo = new TextField();
        motivo.setPromptText("Vacaciones, formación…");
        Label aviso = Ui.etiqueta("", "texto-error");
        aviso.setWrapText(true);
        HBox alta = new HBox(10, Ui.campo("Desde", desde), Ui.campo("Hasta", hasta), Ui.campo("Motivo", motivo),
                Ui.boton("Añadir", "boton-primario", () -> Ui.ejecutar(ctx.api().crearAusencia(b.id(),
                        new AusenciaPeticion(desde.getValue(), hasta.getValue(), motivo.getText().trim())), a -> {
                    aviso.setText("");
                    lvm.cargar();
                }, e -> aviso.setText(e.mensajeCompleto()))));
        alta.setAlignment(Pos.BOTTOM_LEFT);
        lvm.cargar();
        VBox v = new VBox(12, alta, aviso, panel);
        VBox.setVgrow(panel, Priority.ALWAYS);
        v.setStyle("-fx-padding: 14 0 0 0;");
        return v;
    }
}
