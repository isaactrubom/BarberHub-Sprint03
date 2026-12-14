package com.barberhub.desktop.vista;

import com.barberhub.desktop.Contexto;
import com.barberhub.desktop.Contexto.Prerelleno;
import com.barberhub.desktop.estado.EstadoUi;
import com.barberhub.desktop.modelo.Dto.Agenda;
import com.barberhub.desktop.modelo.Dto.ColumnaBarbero;
import com.barberhub.desktop.modelo.Dto.Reserva;
import com.barberhub.desktop.vistamodelo.AgendaVM;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

/** D10 · Dashboard de recepción: resumen del día, próximas citas y barberos trabajando hoy. */
public class DashboardVista extends BorderPane implements Ciclo {

    private final Contexto ctx;
    private final AgendaVM vm;
    private final Ui.EstadoPane panel;

    public DashboardVista(Contexto ctx) {
        this.ctx = ctx;
        this.vm = new AgendaVM(ctx.api());
        panel = new Ui.EstadoPane(() -> vm.cargar(false));
        HBox cab = new HBox(new VBox(4, Ui.etiqueta("Hola, " + ctx.usuario().nombre(), "titulo"),
                Ui.etiqueta(Ui.fechaLarga(LocalDate.now()) + " · Navaja Studio", "subtitulo")), Ui.espacio(),
                Ui.boton("+  Nueva reserva", "boton-primario", () -> ctx.nuevaReserva(Prerelleno.VACIO)));
        cab.getStyleClass().add("cabecera");
        cab.setAlignment(Pos.CENTER_LEFT);
        vm.estado.addListener((o, a, n) -> panel.mostrar(n, n instanceof EstadoUi.Exito<Agenda> ok ? contenido(ok.datos()) : null));
        VBox centro = new VBox(panel);
        centro.getStyleClass().add("contenido");
        VBox.setVgrow(panel, Priority.ALWAYS);
        setTop(cab);
        setCenter(centro);
    }

    @Override public void alMostrar() { vm.iniciar(); }
    @Override public void alOcultar() { vm.parar(); }

    private Node contenido(Agenda a) {
        HBox metricas = new HBox(16, metrica(a.resumen().total(), "Reservas hoy"),
                metrica(a.resumen().porAtender(), "Por atender"), metrica(a.resumen().realizadas(), "Realizadas"),
                metrica(a.resumen().canceladas(), "Canceladas"));
        LocalTime ahora = LocalTime.now();
        List<Reserva> proximas = a.barberos().stream().flatMap(c -> c.reservas().stream())
                .filter(r -> "CONFIRMADA".equals(r.estado()))
                .filter(r -> !a.fecha().equals(LocalDate.now()) || !LocalTime.parse(r.horaFin()).isBefore(ahora))
                .sorted(Comparator.comparing(Reserva::horaInicio)).limit(6).toList();
        VBox listaProx = new VBox(8, Ui.etiqueta("Próximas citas", "tarjeta-titulo"));
        if (!a.abierto()) listaProx.getChildren().add(Ui.etiqueta("Hoy la barbería está cerrada (" + Ui.motivoTexto(a.motivo()) + ")", "texto-gris"));
        else if (proximas.isEmpty()) listaProx.getChildren().add(Ui.etiqueta("No quedan citas pendientes hoy", "texto-gris"));
        for (Reserva r : proximas) {
            HBox h = new HBox(12, Ui.etiqueta(r.horaInicio(), "bloque-hora"), new VBox(2,
                    Ui.etiqueta(r.cliente().nombreCompleto(), "etiqueta-campo"),
                    Ui.etiqueta(r.servicio().nombre() + " · " + r.barbero().nombreCompleto(), "texto-gris", "texto-peq")),
                    Ui.espacio(), Ui.origen(r.origen()));
            h.setAlignment(Pos.CENTER_LEFT);
            h.getStyleClass().add("fila-detalle");
            listaProx.getChildren().add(h);
        }
        listaProx.getChildren().add(Ui.boton("Ver la agenda completa →", "enlace", () -> ctx.ir(Contexto.Seccion.AGENDA)));
        listaProx.getStyleClass().add("tarjeta");
        HBox.setHgrow(listaProx, Priority.ALWAYS);

        VBox equipo = new VBox(8, Ui.etiqueta("Barberos hoy", "tarjeta-titulo"));
        for (ColumnaBarbero c : a.barberos()) {
            long citas = c.reservas().stream().filter(r -> !"CANCELADA".equals(r.estado())).count();
            HBox h = new HBox(10, Ui.avatar(c.barbero().iniciales(), 34), new VBox(2,
                    Ui.etiqueta(c.barbero().nombreCompleto(), "etiqueta-campo"),
                    Ui.etiqueta(c.trabaja() ? c.horaInicio() + "–" + c.horaFin() : Ui.motivoTexto(c.motivo()),
                            "texto-gris", "texto-peq")), Ui.espacio(), Ui.etiqueta(citas + " citas", "chip", "chip-realizada"));
            h.setAlignment(Pos.CENTER_LEFT);
            h.getStyleClass().add("fila-detalle");
            equipo.getChildren().add(h);
        }
        equipo.getStyleClass().add("tarjeta");
        equipo.setPrefWidth(380);
        return new VBox(16, metricas, new HBox(16, listaProx, equipo));
    }

    private static Node metrica(int valor, String texto) {
        VBox v = new VBox(4, Ui.etiqueta(String.valueOf(valor), "metrica-valor"), Ui.etiqueta(texto, "metrica-texto"));
        v.getStyleClass().add("tarjeta");
        HBox.setHgrow(v, Priority.ALWAYS);
        v.setMaxWidth(Double.MAX_VALUE);
        return v;
    }
}
