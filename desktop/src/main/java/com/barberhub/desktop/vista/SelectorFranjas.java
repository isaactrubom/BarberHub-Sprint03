package com.barberhub.desktop.vista;

import com.barberhub.desktop.modelo.Dto.Franja;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;

import java.util.List;

/**
 * Componente de franja horaria, el mismo que la app móvil: solo se pueden elegir las LIBRES;
 * las ocupadas, las que no caben y las pasadas se ven desactivadas con su motivo.
 */
public class SelectorFranjas extends FlowPane {

    public final ObjectProperty<Franja> seleccion = new SimpleObjectProperty<>();
    private final ToggleGroup grupo = new ToggleGroup();

    public SelectorFranjas() {
        super(10, 10);
        grupo.selectedToggleProperty().addListener((o, a, n) -> seleccion.set(n == null ? null : (Franja) n.getUserData()));
    }

    public void mostrar(List<Franja> franjas, String preseleccion) {
        getChildren().clear();
        grupo.getToggles().clear();
        seleccion.set(null);
        for (Franja f : franjas) {
            boolean libre = "LIBRE".equals(f.estado());
            ToggleButton b = new ToggleButton(libre ? f.horaInicio() : f.horaInicio() + "\n" + texto(f.estado()));
            b.getStyleClass().add("franja-boton");
            b.setUserData(f);
            b.setToggleGroup(grupo);
            b.setDisable(!libre);
            b.setStyle(libre ? "" : "-fx-strikethrough: true;");
            getChildren().add(b);
            if (libre && f.horaInicio().equals(preseleccion)) b.setSelected(true);
        }
    }

    private static String texto(String estado) {
        return switch (estado) {
            case "OCUPADA" -> "Ocupada";
            case "NO_CABE" -> "No cabe";
            case "PASADA" -> "Pasada";
            default -> estado;
        };
    }
}
