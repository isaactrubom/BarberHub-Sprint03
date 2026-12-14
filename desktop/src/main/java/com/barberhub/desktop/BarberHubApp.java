package com.barberhub.desktop;

import com.barberhub.desktop.api.ApiCliente;
import com.barberhub.desktop.api.HttpApiCliente;
import com.barberhub.desktop.api.MockApiCliente;
import com.barberhub.desktop.vista.LoginVista;
import com.barberhub.desktop.vista.VentanaPrincipal;
import com.barberhub.desktop.vistamodelo.LoginVM;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.util.Map;

/** Aplicación de escritorio de recepción de BarberHub (JavaFX, patrón MVVM). */
public class BarberHubApp extends Application {

    public static final String API_POR_DEFECTO = "http://localhost:8080/api/v1";
    private Stage ventana;
    private Contexto contexto;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        java.util.Locale.setDefault(com.barberhub.desktop.vista.Ui.ES);   // fechas dd/MM/aaaa en los selectores
        for (String f : new String[]{"Inter-Regular", "Inter-Medium", "Inter-SemiBold", "Inter-Bold", "DMSerifDisplay-Regular"}) {
            Font.loadFont(BarberHubApp.class.getResourceAsStream("/fuentes/" + f + ".ttf"), 13);
        }
        Map<String, String> p = getParameters().getNamed();
        boolean demo = getParameters().getUnnamed().contains("--demo") || p.containsKey("demo");
        String url = p.getOrDefault("api", System.getenv().getOrDefault("BH_API_URL", API_POR_DEFECTO));
        ApiCliente api = demo ? new MockApiCliente()
                : new HttpApiCliente(url, e -> Platform.runLater(() -> mostrarLogin("Tu sesión ha caducado. Vuelve a entrar.")));
        contexto = new Contexto(api);
        ventana = stage;
        stage.setTitle("BarberHub · Recepción" + (demo ? " (modo demo)" : ""));
        stage.setMinWidth(1180);
        stage.setMinHeight(760);
        stage.setScene(new Scene(new javafx.scene.layout.Pane(), 1440, 900));
        stage.getScene().getStylesheets().add(BarberHubApp.class.getResource("/css/barberhub.css").toExternalForm());
        mostrarLogin(null);
        stage.show();

        if (p.containsKey("capturas")) {
            Capturas.ejecutar(this, stage, p.get("capturas"), p.getOrDefault("usuario", "laura.gomez@navajastudio.example"),
                    p.getOrDefault("password", "Barber2026!"),
                    p.containsKey("fecha") ? java.time.LocalDate.parse(p.get("fecha")) : java.time.LocalDate.now());
        }
    }

    void mostrarLogin(String aviso) {
        contexto.api().cerrarSesion();
        LoginVM vm = new LoginVM(contexto.api());
        cambiar(new LoginVista(vm, aviso, u -> {
            contexto.usuario(u);
            mostrarPrincipal();
        }));
    }

    VentanaPrincipal mostrarPrincipal() {
        VentanaPrincipal v = new VentanaPrincipal(contexto, () -> mostrarLogin(null));
        cambiar(v);
        return v;
    }

    Contexto contexto() {
        return contexto;
    }

    private void cambiar(Parent raiz) {
        ventana.getScene().setRoot(raiz);
    }
}
