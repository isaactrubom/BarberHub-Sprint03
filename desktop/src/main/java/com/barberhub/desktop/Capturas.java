package com.barberhub.desktop;

import com.barberhub.desktop.Contexto.Prerelleno;
import com.barberhub.desktop.Contexto.Seccion;
import com.barberhub.desktop.vista.Ui;
import com.barberhub.desktop.vista.VentanaPrincipal;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.control.ComboBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Utilidad para la memoria: recorre las pantallas con datos reales del backend y guarda una
 * captura PNG de cada una (--capturas=carpeta). No forma parte del uso normal de la app.
 */
final class Capturas {
    private Capturas() {
    }

    static void ejecutar(BarberHubApp app, Stage stage, String carpeta, String usuario, String password, LocalDate dia) {
        File dir = new File(carpeta);
        dir.mkdirs();
        List<KeyFrame> pasos = new ArrayList<>();
        double[] t = {1.5};
        VentanaPrincipal[] v = new VentanaPrincipal[1];
        java.util.function.BiConsumer<Double, Runnable> en = (seg, r) -> { t[0] += seg; pasos.add(new KeyFrame(Duration.seconds(t[0]), e -> r.run())); };

        en.accept(0.0, () -> guardar(stage, dir, "D01_login.png"));
        en.accept(0.5, () -> Ui.ejecutar(app.contexto().api().login(usuario, password), r -> {
            app.contexto().usuario(r.usuario());
            v[0] = app.mostrarPrincipal();
            v[0].verAgendaDia(dia);
        }, e -> System.err.println("Login de capturas fallido: " + e.getMessage())));
        en.accept(3.0, () -> guardar(stage, dir, "D20_agenda_por_barbero.png"));
        // Mientras tanto, un script externo reserva desde la "app" (cliente): el sondeo la detecta
        en.accept(16.0, () -> guardar(stage, dir, "D20b_agenda_reserva_llega_desde_app.png"));
        en.accept(0.5, () -> Ui.ejecutar(app.contexto().api().agenda(dia), a -> a.barberos().stream()
                .flatMap(c -> c.reservas().stream()).findFirst().ifPresent(r -> v[0].abrirDetalle(r, x -> { })), e -> { }));
        en.accept(1.5, () -> guardar(stage, dir, "D21_detalle_reserva.png"));
        en.accept(0.5, () -> v[0].ir(Seccion.DASHBOARD));
        en.accept(2.5, () -> guardar(stage, dir, "D10_dashboard.png"));
        en.accept(0.5, () -> app.contexto().nuevaReserva(new Prerelleno(1, dia, null)));
        en.accept(2.0, () -> {
            var combos = stage.getScene().getRoot().lookupAll(".combo-box").stream().map(n -> (ComboBox<?>) n).toList();
            if (!combos.isEmpty() && combos.getFirst().getItems().size() > 2) combos.getFirst().getSelectionModel().select(2);
        });
        en.accept(2.5, () -> guardar(stage, dir, "D31_nueva_reserva.png"));
        en.accept(0.5, () -> v[0].ir(Seccion.RESERVAS));
        en.accept(2.5, () -> guardar(stage, dir, "D30_reservas.png"));
        en.accept(0.5, () -> v[0].ir(Seccion.SERVICIOS));
        en.accept(2.5, () -> guardar(stage, dir, "D40_servicios.png"));
        en.accept(0.5, () -> v[0].ir(Seccion.BARBEROS));
        en.accept(2.5, () -> guardar(stage, dir, "D50_barberos.png"));
        en.accept(0.5, () -> v[0].ir(Seccion.HORARIOS));
        en.accept(2.5, () -> guardar(stage, dir, "D60_horarios_festivos.png"));
        en.accept(1.0, Platform::exit);
        new Timeline(pasos.toArray(KeyFrame[]::new)).play();
    }

    private static void guardar(Stage stage, File dir, String nombre) {
        try {
            ImageIO.write(SwingFXUtils.fromFXImage(stage.getScene().snapshot(null), null), "png", new File(dir, nombre));
            System.out.println("Captura: " + nombre);
        } catch (IOException e) {
            System.err.println("No se pudo guardar " + nombre + ": " + e.getMessage());
        }
    }
}
