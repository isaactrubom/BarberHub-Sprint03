package com.barberhub.desktop.vista;

/** Vistas que necesitan saber cuándo se muestran u ocultan (para empezar o parar el refresco). */
public interface Ciclo {
    default void alMostrar() { }
    default void alOcultar() { }
}
