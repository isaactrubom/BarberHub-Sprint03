package com.barberhub.desktop.vista;

import com.barberhub.desktop.modelo.Dto.Usuario;
import com.barberhub.desktop.vistamodelo.LoginVM;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/** D01 · Login del personal y D02 · error de autenticación. */
public class LoginVista extends BorderPane {

    public LoginVista(LoginVM vm, String avisoInicial, Consumer<Usuario> alEntrar) {
        Label marca = Ui.etiqueta("BarberHub", "marca");
        marca.setStyle("-fx-font-size: 40px;");
        Label sub = Ui.etiqueta("Recepción · Navaja Studio", "marca-sub");
        VBox izquierda = new VBox(10, marca, sub, Ui.espacio(),
                Ui.etiqueta("La agenda de todos los barberos, en una sola pantalla.", "marca-sub"));
        izquierda.getStyleClass().add("sidebar");
        izquierda.setPrefWidth(460);
        izquierda.setPadding(new Insets(60));

        TextField email = new TextField();
        email.setPromptText("tu.email@navajastudio.example");
        email.textProperty().bindBidirectional(vm.email);
        PasswordField pass = new PasswordField();
        pass.setPromptText("Contraseña");
        pass.textProperty().bindBidirectional(vm.password);

        Label error = Ui.etiqueta("", "texto-error");
        error.textProperty().bind(vm.error);
        error.setWrapText(true);
        HBox cajaError = new HBox(error);
        cajaError.getStyleClass().add("aviso-error");
        cajaError.visibleProperty().bind(vm.error.isNotEmpty());
        cajaError.managedProperty().bind(cajaError.visibleProperty());
        if (avisoInicial != null) vm.error.set(avisoInicial);

        Button entrar = Ui.boton("Entrar", "boton-primario", () -> vm.entrar(alEntrar));
        entrar.setMaxWidth(Double.MAX_VALUE);
        entrar.setDefaultButton(true);
        entrar.disableProperty().bind(vm.cargando);
        ProgressIndicator rueda = new ProgressIndicator();
        rueda.setMaxSize(22, 22);
        rueda.visibleProperty().bind(vm.cargando);

        VBox form = new VBox(16,
                Ui.etiqueta("Acceso del personal", "titulo"),
                Ui.etiqueta("Solo para recepción. Los clientes reservan desde la app móvil.", "texto-gris"),
                cajaError, Ui.campo("Email", email), Ui.campo("Contraseña", pass), entrar, rueda);
        form.getStyleClass().add("tarjeta");
        form.setMaxWidth(420);
        form.setPadding(new Insets(32));
        form.setAlignment(Pos.CENTER_LEFT);
        VBox centro = new VBox(form);
        centro.setAlignment(Pos.CENTER);
        setLeft(izquierda);
        setCenter(centro);
    }
}
