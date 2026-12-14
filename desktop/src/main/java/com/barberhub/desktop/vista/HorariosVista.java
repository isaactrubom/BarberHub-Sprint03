package com.barberhub.desktop.vista;

import com.barberhub.desktop.Contexto;
import com.barberhub.desktop.modelo.Dto.DiaEspecial;
import com.barberhub.desktop.modelo.Dto.DiaEspecialPeticion;
import com.barberhub.desktop.modelo.Dto.DiaHorario;
import com.barberhub.desktop.vistamodelo.ListaVM;
import com.barberhub.desktop.estado.EstadoUi;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Horario semanal de la barbería y festivos / horarios especiales (requisito de la guía del Sprint 03). */
public class HorariosVista extends BorderPane implements Ciclo {

    static final String[] DIAS = {"LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO", "DOMINGO"};
    private final Contexto ctx;
    private final List<FilaHorario> filas = new ArrayList<>();
    private final Label avisoSemana = new Label();
    private final ListaVM<DiaEspecial> especiales;
    private final TableView<DiaEspecial> tabla = Tablas.tabla();
    private final Label avisoEspecial = new Label();

    public HorariosVista(Contexto ctx) {
        this.ctx = ctx;
        especiales = new ListaVM<>(() -> ctx.api().diasEspeciales(LocalDate.now(), LocalDate.now().plusYears(1)),
                "No hay festivos ni horarios especiales programados");
        HBox cab = new HBox(new VBox(4, Ui.etiqueta("Horarios y festivos", "titulo"),
                Ui.etiqueta("Horario de apertura de Navaja Studio. La jornada de cada barbero se edita en Barberos.", "subtitulo")));
        cab.getStyleClass().add("cabecera");

        // Horario semanal
        GridPane g = new GridPane();
        g.setHgap(14);
        g.setVgap(8);
        for (int i = 0; i < 7; i++) {
            FilaHorario f = new FilaHorario(DIAS[i]);
            filas.add(f);
            g.addRow(i, Ui.etiqueta(Ui.mayus(DIAS[i].toLowerCase(Ui.ES)), "etiqueta-campo"), f.abierto, f.inicio,
                    Ui.etiqueta("a", "texto-gris"), f.fin);
        }
        avisoSemana.setWrapText(true);
        VBox semana = new VBox(12, Ui.etiqueta("Horario semanal", "tarjeta-titulo"), g,
                Ui.boton("Guardar horario", "boton-primario", this::guardarSemana), avisoSemana);
        semana.getStyleClass().add("tarjeta");

        // Días especiales
        DatePicker fecha = new DatePicker();
        CheckBox cerrado = new CheckBox("Cerrado todo el día");
        cerrado.setSelected(true);
        ComboBox<String> ini = FilaHorario.horas(), fin = FilaHorario.horas();
        ini.setValue("10:00");
        fin.setValue("14:00");
        ini.disableProperty().bind(cerrado.selectedProperty());
        fin.disableProperty().bind(cerrado.selectedProperty());
        TextField desc = new TextField();
        desc.setPromptText("Ej.: Festivo local");
        avisoEspecial.setWrapText(true);
        tabla.getColumns().addAll(List.of(
                Tablas.texto("Fecha", d -> Ui.fechaCorta(d.fecha()), 170),
                Tablas.texto("Horario", d -> d.cerrado() ? "Cerrado" : d.horaApertura() + "–" + d.horaCierre(), 110),
                Tablas.texto("Motivo", DiaEspecial::descripcion, 200),
                Tablas.nodo("", d -> Ui.boton("Eliminar", "enlace", () -> borrar(d)), 90)));
        Ui.EstadoPane panel = new Ui.EstadoPane(especiales::cargar);
        especiales.estado.addListener((o, a, n) -> {
            if (n instanceof EstadoUi.Exito<List<DiaEspecial>> ok) tabla.getItems().setAll(ok.datos());
            panel.mostrar(n, tabla);
        });
        HBox alta = new HBox(10, Ui.campo("Fecha", fecha), new VBox(6, new Label(" "), cerrado), Ui.campo("Abre", ini),
                Ui.campo("Cierra", fin), Ui.campo("Motivo", desc));
        alta.setAlignment(Pos.BOTTOM_LEFT);
        VBox diaEsp = new VBox(12, Ui.etiqueta("Festivos y horarios especiales", "tarjeta-titulo"), alta,
                Ui.boton("Añadir día especial", "boton-primario", () -> {
                    if (fecha.getValue() == null) { avisoEspecial.setText("Elige la fecha"); return; }
                    Ui.ejecutar(ctx.api().crearDiaEspecial(new DiaEspecialPeticion(fecha.getValue(), cerrado.isSelected(),
                            cerrado.isSelected() ? null : ini.getValue(), cerrado.isSelected() ? null : fin.getValue(),
                            desc.getText().trim())), d -> {
                        avisoEspecial.setText("");
                        ctx.toast("Día especial añadido", Ui.fechaCorta(d.fecha()) + " · " + d.descripcion());
                        especiales.cargar();
                    }, e -> avisoEspecial.setText(e.mensajeCompleto()));
                }), avisoEspecial, panel);
        diaEsp.getStyleClass().add("tarjeta");
        VBox.setVgrow(panel, Priority.ALWAYS);
        HBox.setHgrow(diaEsp, Priority.ALWAYS);
        HBox contenido = new HBox(16, semana, diaEsp);
        contenido.getStyleClass().add("contenido");
        setTop(cab);
        setCenter(contenido);
    }

    @Override public void alMostrar() {
        Ui.ejecutar(ctx.api().barberia(), b -> {
            for (int i = 0; i < 7; i++) filas.get(i).mostrar(b.horario().get(i).abierto(), b.horario().get(i).horaApertura(),
                    b.horario().get(i).horaCierre());
        }, e -> avisoSemana.setText(e.mensajeCompleto()));
        especiales.cargar();
    }

    private void guardarSemana() {
        List<DiaHorario> dias = filas.stream().map(f -> new DiaHorario(f.dia, f.abierto.isSelected(),
                f.abierto.isSelected() ? f.inicio.getValue() : null, f.abierto.isSelected() ? f.fin.getValue() : null)).toList();
        Ui.ejecutar(ctx.api().cambiarHorario(dias), b -> {
            avisoSemana.getStyleClass().setAll("label");
            avisoSemana.setText("Horario guardado");
            ctx.toast("Horario actualizado", "La disponibilidad de la app ya usa el nuevo horario");
        }, e -> {
            avisoSemana.getStyleClass().setAll("label", "texto-error");
            avisoSemana.setText(e.mensajeCompleto());
        });
    }

    private void borrar(DiaEspecial d) {
        if (!Ui.confirmar(getScene().getWindow(), "Eliminar día especial", "Ese día volverá a aplicarse el horario semanal.",
                "Eliminar", true)) return;
        Ui.ejecutar(ctx.api().borrarDiaEspecial(d.id()), v -> especiales.cargar(),
                e -> Ui.error(getScene().getWindow(), "No se ha podido eliminar", e));
    }

    /** Fila editable de un día: casilla de abierto/trabaja y horas de inicio y fin. */
    static class FilaHorario {
        final String dia;
        final CheckBox abierto = new CheckBox();
        final ComboBox<String> inicio = horas(), fin = horas();

        FilaHorario(String dia) {
            this.dia = dia;
            inicio.disableProperty().bind(abierto.selectedProperty().not());
            fin.disableProperty().bind(abierto.selectedProperty().not());
        }

        void mostrar(Boolean activo, String ini, String f) {
            abierto.setSelected(Boolean.TRUE.equals(activo));
            inicio.setValue(ini == null ? "10:00" : ini);
            fin.setValue(f == null ? "20:00" : f);
        }

        static ComboBox<String> horas() {
            ComboBox<String> c = new ComboBox<>();
            for (int h = 7; h <= 23; h++) for (int m = 0; m < 60; m += 30) c.getItems().add(String.format("%02d:%02d", h, m));
            c.setPrefWidth(100);
            return c;
        }
    }
}
