package com.barberhub.desktop.vistamodelo;

import com.barberhub.desktop.estado.EstadoUi;
import com.barberhub.desktop.vista.Ui;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** ViewModel genérico para pantallas de listado: expone el estado (cargando/éxito/error/vacío). */
public class ListaVM<T> {
    public final ObjectProperty<EstadoUi<List<T>>> estado = new SimpleObjectProperty<>(new EstadoUi.Cargando<>());
    private final Supplier<CompletableFuture<List<T>>> fuente;
    private final String mensajeVacio;

    public ListaVM(Supplier<CompletableFuture<List<T>>> fuente, String mensajeVacio) {
        this.fuente = fuente;
        this.mensajeVacio = mensajeVacio;
    }

    public void cargar() {
        estado.set(new EstadoUi.Cargando<>());
        Ui.ejecutar(fuente.get(),
                lista -> estado.set(lista.isEmpty() ? new EstadoUi.Vacio<>(mensajeVacio) : new EstadoUi.Exito<>(lista)),
                e -> estado.set(Ui.errorUi(e)));
    }
}
