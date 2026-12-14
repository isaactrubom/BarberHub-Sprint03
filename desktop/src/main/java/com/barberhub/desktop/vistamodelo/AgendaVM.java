package com.barberhub.desktop.vistamodelo;

import com.barberhub.desktop.api.ApiCliente;
import com.barberhub.desktop.estado.EstadoUi;
import com.barberhub.desktop.modelo.Dto.Agenda;
import com.barberhub.desktop.modelo.Dto.ColumnaBarbero;
import com.barberhub.desktop.modelo.Dto.Reserva;
import com.barberhub.desktop.vista.Ui;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * ViewModel de la agenda diaria (D20). Refresco reactivo: vuelve a pedir GET /agenda cada
 * 8 segundos (sin parpadeo de "cargando") y detecta las reservas nuevas que llegan desde la
 * app Android para resaltarlas y avisar a recepción.
 */
public class AgendaVM {

    public static final int SEGUNDOS_REFRESCO = 8;

    public final ObjectProperty<LocalDate> fecha = new SimpleObjectProperty<>(LocalDate.now());
    public final ObjectProperty<Integer> barberoFiltro = new SimpleObjectProperty<>(null);
    public final ObjectProperty<EstadoUi<Agenda>> estado = new SimpleObjectProperty<>(new EstadoUi.Cargando<>());
    public final ObjectProperty<LocalDateTime> actualizada = new SimpleObjectProperty<>();
    /** Reservas que han aparecido desde la app mientras la agenda estaba abierta. */
    public final Set<Integer> nuevas = new HashSet<>();

    private final ApiCliente api;
    private final Timeline sondeo;
    private Set<Integer> conocidas = null;
    private LocalDate fechaConocidas = null;
    private Consumer<Reserva> alLlegarNueva = r -> { };

    public AgendaVM(ApiCliente api) {
        this.api = api;
        sondeo = new Timeline(new KeyFrame(Duration.seconds(SEGUNDOS_REFRESCO), e -> cargar(true)));
        sondeo.setCycleCount(Timeline.INDEFINITE);
        fecha.addListener((o, a, n) -> cargar(false));
    }

    public void alLlegarNueva(Consumer<Reserva> c) { this.alLlegarNueva = c; }

    public void iniciar() {
        cargar(false);
        if (!api.esSimulado()) sondeo.play();
    }

    public void parar() { sondeo.stop(); }

    public void irA(LocalDate f) { fecha.set(f); }
    public void diaAnterior() { fecha.set(fecha.get().minusDays(1)); }
    public void diaSiguiente() { fecha.set(fecha.get().plusDays(1)); }

    public void marcarNueva(int idReserva) { nuevas.add(idReserva); }

    public void cargar(boolean silencioso) {
        if (!silencioso) estado.set(new EstadoUi.Cargando<>());
        LocalDate dia = fecha.get();
        Ui.ejecutar(api.agenda(dia), agenda -> {
            if (!dia.equals(fecha.get())) return;               // respuesta de un día que ya no se ve
            detectarNuevas(agenda);
            actualizada.set(LocalDateTime.now());
            estado.set(agenda.barberos().isEmpty()
                    ? new EstadoUi.Vacio<>("No hay barberos dados de alta")
                    : new EstadoUi.Exito<>(agenda));
        }, e -> {
            // En un refresco silencioso se conserva lo que ya se ve; solo se avisa si se pierde la conexión
            if (!silencioso || !(estado.get() instanceof EstadoUi.Exito)) estado.set(Ui.errorUi(e));
        });
    }

    private void detectarNuevas(Agenda agenda) {
        Set<Integer> ids = new HashSet<>();
        for (ColumnaBarbero c : agenda.barberos()) for (Reserva r : c.reservas()) ids.add(r.id());
        if (conocidas != null && agenda.fecha().equals(fechaConocidas)) {
            for (ColumnaBarbero c : agenda.barberos()) {
                for (Reserva r : c.reservas()) {
                    if (!conocidas.contains(r.id()) && "APP".equals(r.origen())) {
                        nuevas.add(r.id());
                        alLlegarNueva.accept(r);
                    }
                }
            }
        }
        conocidas = ids;
        fechaConocidas = agenda.fecha();
    }
}
