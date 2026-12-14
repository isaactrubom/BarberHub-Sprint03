package com.barberhub.desktop.vista;

import com.barberhub.desktop.api.ApiException;
import com.barberhub.desktop.estado.EstadoUi;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Componentes visuales reutilizables (mismo sistema de diseño que el prototipo) y utilidades de hilo. */
public final class Ui {

    public static final Locale ES = Locale.forLanguageTag("es-ES");
    public static final DateTimeFormatter DD_MM_AAAA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Ui() {
    }

    // ---- Asincronía: la llamada va en segundo plano y el resultado vuelve al hilo de JavaFX ----
    public static <T> void ejecutar(CompletableFuture<T> futuro, Consumer<T> ok, Consumer<ApiException> error) {
        futuro.whenComplete((valor, fallo) -> Platform.runLater(() -> {
            if (fallo != null) error.accept(ApiException.de(fallo));
            else ok.accept(valor);
        }));
    }

    public static <T> EstadoUi<T> errorUi(ApiException e) {
        return new EstadoUi.Error<>(e.esSinConexion() ? "Sin conexión con el servidor" : "No se ha podido cargar",
                e.mensajeCompleto(), e.esSinConexion());
    }

    // ---- Textos ----
    public static String fechaLarga(LocalDate f) {
        String dia = f.getDayOfWeek().getDisplayName(TextStyle.FULL, ES);
        String mes = f.getMonth().getDisplayName(TextStyle.FULL, ES);
        return mayus(dia) + ", " + f.getDayOfMonth() + " de " + mes + " de " + f.getYear();
    }

    public static String fechaCorta(LocalDate f) {
        String dia = f.getDayOfWeek().getDisplayName(TextStyle.FULL, ES);
        String mes = f.getMonth().getDisplayName(TextStyle.SHORT, ES).replace(".", "");
        return mayus(dia) + ", " + f.getDayOfMonth() + " " + mes + " " + f.getYear();
    }

    public static String mayus(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(ES) + s.substring(1);
    }

    public static String estadoTexto(String estado) {
        return switch (estado) {
            case "CONFIRMADA" -> "Confirmada";
            case "REALIZADA" -> "Realizada";
            case "CANCELADA" -> "Cancelada";
            default -> mayus(estado.toLowerCase(ES));
        };
    }

    public static String origenTexto(String origen) {
        return switch (origen) {
            case "APP" -> "APP";
            case "TELEFONO" -> "TELÉFONO";
            case "PRESENCIAL" -> "PRESENCIAL";
            default -> origen;
        };
    }

    public static String motivoTexto(String motivo) {
        if (motivo == null) return "";
        return switch (motivo) {
            case "CERRADO" -> "Barbería cerrada";
            case "FESTIVO" -> "Festivo";
            case "NO_TRABAJA" -> "No trabaja este día";
            case "AUSENCIA" -> "Ausente (vacaciones o permiso)";
            default -> motivo;
        };
    }

    // ---- Componentes ----
    public static Label chip(String estado) {
        Label l = new Label("● " + estadoTexto(estado));
        l.getStyleClass().addAll("chip", "chip-" + estado.toLowerCase(ES));
        return l;
    }

    public static Label etiqueta(String texto, String... clases) {
        Label l = new Label(texto);
        l.getStyleClass().addAll(clases);
        return l;
    }

    public static Label origen(String origen) {
        return etiqueta(origenTexto(origen), "etiqueta-origen");
    }

    public static StackPane avatar(String iniciales, double tam) {
        Label l = new Label(iniciales.toUpperCase(ES));
        l.getStyleClass().add("avatar");
        l.setMinSize(tam, tam);
        l.setMaxSize(tam, tam);
        l.setStyle("-fx-font-size: " + Math.round(tam * 0.36) + "px;");
        return new StackPane(l);
    }

    public static Button boton(String texto, String clase, Runnable accion) {
        Button b = new Button(texto);
        b.getStyleClass().add(clase);
        b.setOnAction(e -> accion.run());
        return b;
    }

    public static Region espacio() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    public static VBox campo(String etiqueta, Node control) {
        VBox v = new VBox(6, etiqueta(etiqueta, "etiqueta-campo"), control);
        if (control instanceof Region r) r.setMaxWidth(Double.MAX_VALUE);
        return v;
    }

    public static HBox aviso(String clase, String texto) {
        Label l = new Label(texto);
        l.setWrapText(true);
        HBox h = new HBox(l);
        h.getStyleClass().add(clase);
        return h;
    }

    /** Contenedor que pinta los 4 estados de la guía: cargando, éxito, error y vacío. */
    public static class EstadoPane extends StackPane {
        private final Runnable reintentar;

        public EstadoPane(Runnable reintentar) {
            this.reintentar = reintentar;
            setMinHeight(160);
        }

        public void mostrar(EstadoUi<?> estado, Node contenidoSiExito) {
            getChildren().clear();
            switch (estado) {
                case EstadoUi.Cargando<?> c -> {
                    ProgressIndicator p = new ProgressIndicator();
                    p.setMaxSize(42, 42);
                    getChildren().add(caja(p, etiqueta("Cargando…", "texto-gris")));
                }
                case EstadoUi.Exito<?> e -> getChildren().add(contenidoSiExito);
                case EstadoUi.Vacio<?> v -> getChildren().add(caja(etiqueta("○", "estado-icono", "texto-gris"),
                        etiqueta(v.mensaje(), "estado-titulo")));
                case EstadoUi.Error<?> err -> {
                    Label msg = etiqueta(err.mensaje(), "texto-gris");
                    msg.setWrapText(true);
                    msg.setMaxWidth(460);
                    msg.setAlignment(Pos.CENTER);
                    getChildren().add(caja(etiqueta(err.sinConexion() ? "⚠" : "✕", "estado-icono"),
                            etiqueta(err.titulo(), "estado-titulo"), msg,
                            boton("Reintentar", "boton-primario", reintentar)));
                }
            }
        }

        private static VBox caja(Node... nodos) {
            VBox v = new VBox(nodos);
            v.getStyleClass().add("estado-caja");
            return v;
        }
    }

    // ---- Diálogos ----
    public static boolean confirmar(Window w, String titulo, String texto, String botonSi, boolean peligroso) {
        ButtonType si = new ButtonType(botonSi, ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Volver", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert a = new Alert(Alert.AlertType.NONE, texto, no, si);
        a.initOwner(w);
        a.setTitle(titulo);
        a.setHeaderText(titulo);
        estilo(a);
        Button b = (Button) a.getDialogPane().lookupButton(si);
        b.getStyleClass().add(peligroso ? "boton-peligro" : "boton-primario");
        a.getDialogPane().lookupButton(no).getStyleClass().add("boton-secundario");
        return a.showAndWait().filter(r -> r == si).isPresent();
    }

    public static void error(Window w, String titulo, ApiException e) {
        Alert a = new Alert(Alert.AlertType.ERROR, e.mensajeCompleto(), ButtonType.OK);
        a.initOwner(w);
        a.setTitle(titulo);
        a.setHeaderText(titulo);
        estilo(a);
        a.showAndWait();
    }

    public static void estilo(javafx.scene.control.Dialog<?> d) {
        d.getDialogPane().getStylesheets().add(Ui.class.getResource("/css/barberhub.css").toExternalForm());
        d.getDialogPane().setPadding(new Insets(6));
    }
}
