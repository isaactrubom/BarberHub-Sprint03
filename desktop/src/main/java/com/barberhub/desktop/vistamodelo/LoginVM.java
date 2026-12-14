package com.barberhub.desktop.vistamodelo;

import com.barberhub.desktop.api.ApiCliente;
import com.barberhub.desktop.modelo.Dto.Usuario;
import com.barberhub.desktop.vista.Ui;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.function.Consumer;

/** ViewModel del login de recepción (D01 / D02). */
public class LoginVM {
    public final StringProperty email = new SimpleStringProperty("");
    public final StringProperty password = new SimpleStringProperty("");
    public final StringProperty error = new SimpleStringProperty("");
    public final BooleanProperty cargando = new SimpleBooleanProperty(false);

    private final ApiCliente api;

    public LoginVM(ApiCliente api) {
        this.api = api;
    }

    public void entrar(Consumer<Usuario> alEntrar) {
        if (email.get().isBlank() || password.get().isBlank()) {
            error.set("Escribe tu email y tu contraseña");
            return;
        }
        error.set("");
        cargando.set(true);
        Ui.ejecutar(api.login(email.get().trim(), password.get()), r -> {
            cargando.set(false);
            password.set("");
            alEntrar.accept(r.usuario());
        }, e -> {
            cargando.set(false);
            error.set(e.getMessage());
        });
    }
}
