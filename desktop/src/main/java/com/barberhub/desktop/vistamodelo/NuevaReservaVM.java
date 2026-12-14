package com.barberhub.desktop.vistamodelo;

import com.barberhub.desktop.api.ApiCliente;
import com.barberhub.desktop.api.ApiException;
import com.barberhub.desktop.estado.EstadoUi;
import com.barberhub.desktop.modelo.Dto.*;
import com.barberhub.desktop.vista.Ui;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * ViewModel de D31 · Nueva reserva telefónica o presencial. La disponibilidad se pide a la API
 * (misma regla que la app) cada vez que cambian servicio, barbero o fecha. Si al confirmar la
 * franja ya está ocupada (409), se identifica el conflicto, se recargan las franjas y se
 * proponen otros barberos libres: nunca se confirma una reserva que choque.
 */
public class NuevaReservaVM {

    public final StringProperty origen = new SimpleStringProperty("TELEFONO");
    public final ObjectProperty<Cliente> cliente = new SimpleObjectProperty<>();
    public final ObjectProperty<Servicio> servicio = new SimpleObjectProperty<>();
    public final ObjectProperty<Barbero> barbero = new SimpleObjectProperty<>();
    public final ObjectProperty<LocalDate> fecha = new SimpleObjectProperty<>(LocalDate.now());
    public final ObjectProperty<Franja> franja = new SimpleObjectProperty<>();
    public final StringProperty notas = new SimpleStringProperty("");
    public final ObservableList<Cliente> resultados = FXCollections.observableArrayList();
    public final ObservableList<Servicio> servicios = FXCollections.observableArrayList();
    public final ObservableList<Barbero> barberos = FXCollections.observableArrayList();
    public final ObjectProperty<EstadoUi<Disponibilidad>> disponibilidad = new SimpleObjectProperty<>(
            new EstadoUi.Vacio<>("Elige servicio, barbero y fecha para ver las horas libres"));
    public final ObjectProperty<Map<Integer, BarberoDisponible>> libresPorBarbero = new SimpleObjectProperty<>(Map.of());
    public final StringProperty error = new SimpleStringProperty("");
    public final StringProperty alternativas = new SimpleStringProperty("");
    public final BooleanProperty guardando = new SimpleBooleanProperty(false);
    public String horaPreseleccionada;

    public final BooleanBinding puedeConfirmar;
    private final ApiCliente api;

    public NuevaReservaVM(ApiCliente api) {
        this.api = api;
        puedeConfirmar = Bindings.createBooleanBinding(() -> cliente.get() != null && servicio.get() != null
                        && barbero.get() != null && fecha.get() != null && franja.get() != null && !guardando.get(),
                cliente, servicio, barbero, fecha, franja, guardando);
        servicio.addListener((o, a, n) -> { recargarDisponibilidad(); recargarBarberos(); });
        barbero.addListener((o, a, n) -> recargarDisponibilidad());
        fecha.addListener((o, a, n) -> { recargarDisponibilidad(); recargarBarberos(); });
    }

    public void cargarCatalogo(Integer barberoId, LocalDate dia, String hora, Consumer<ApiException> alFallar) {
        if (dia != null) fecha.set(dia);
        horaPreseleccionada = hora;
        Ui.ejecutar(api.servicios(false), lista -> servicios.setAll(lista), alFallar);
        Ui.ejecutar(api.barberos(false), lista -> {
            barberos.setAll(lista);
            if (barberoId != null) lista.stream().filter(b -> b.id().equals(barberoId)).findFirst().ifPresent(barbero::set);
        }, alFallar);
    }

    public void buscarClientes(String texto) {
        if (texto == null || texto.isBlank()) {
            resultados.clear();
            return;
        }
        Ui.ejecutar(api.clientes(texto), resultados::setAll, e -> error.set(e.getMessage()));
    }

    public void crearCliente(NuevoClientePeticion p, Consumer<Cliente> ok, Consumer<ApiException> ko) {
        Ui.ejecutar(api.crearCliente(p), c -> {
            cliente.set(c);
            ok.accept(c);
        }, ko);
    }

    public void recargarDisponibilidad() {
        franja.set(null);
        if (servicio.get() == null || barbero.get() == null || fecha.get() == null) return;
        disponibilidad.set(new EstadoUi.Cargando<>());
        LocalDate dia = fecha.get();
        Ui.ejecutar(api.disponibilidad(servicio.get().id(), barbero.get().id(), dia), d -> {
            if (!d.trabaja()) disponibilidad.set(new EstadoUi.Vacio<>(barbero.get().nombreCompleto() + ": "
                    + Ui.motivoTexto(d.motivo()).toLowerCase(Ui.ES) + ". Elige otro barbero u otro día."));
            else if (d.franjas().stream().noneMatch(f -> "LIBRE".equals(f.estado())))
                disponibilidad.set(new EstadoUi.Vacio<>("No quedan horas libres con " + barbero.get().nombreCompleto()
                        + " ese día. Prueba con otro barbero."));
            else disponibilidad.set(new EstadoUi.Exito<>(d));
        }, e -> disponibilidad.set(Ui.errorUi(e)));
    }

    private void recargarBarberos() {
        if (servicio.get() == null || fecha.get() == null) return;
        Ui.ejecutar(api.barberosDisponibles(servicio.get().id(), fecha.get()), d -> libresPorBarbero.set(
                d.barberos().stream().collect(Collectors.toMap(b -> b.barbero().id(), b -> b, (a, b) -> a, HashMap::new))),
                e -> { });
    }

    public void confirmar(Consumer<Reserva> alCrear) {
        error.set("");
        alternativas.set("");
        guardando.set(true);
        ReservaPeticion p = new ReservaPeticion(servicio.get().id(), barbero.get().id(), fecha.get(),
                franja.get().horaInicio(), cliente.get().id(), origen.get(), notas.get().isBlank() ? null : notas.get());
        Ui.ejecutar(api.crearReserva(p), r -> {
            guardando.set(false);
            alCrear.accept(r);
        }, e -> {
            guardando.set(false);
            error.set(e.mensajeCompleto());
            if ("FRANJA_OCUPADA".equals(e.codigo()) || "CLIENTE_OCUPADO".equals(e.codigo())) {
                proponerAlternativas(p);
                recargarDisponibilidad();
            }
        });
    }

    /** Tras un conflicto, busca qué otros barberos tienen hueco a esa misma hora. */
    private void proponerAlternativas(ReservaPeticion p) {
        Ui.ejecutar(api.barberosDisponibles(p.servicioId(), p.fecha()), d -> {
            String libres = d.barberos().stream()
                    .filter(b -> b.trabaja() && !b.barbero().id().equals(p.barberoId()) && b.franjasLibres() > 0)
                    .map(b -> b.barbero().nombreCompleto() + " (primera libre " + b.primeraLibre() + ")")
                    .collect(Collectors.joining(", "));
            alternativas.set(libres.isEmpty() ? "Ningún otro barbero tiene horas libres ese día."
                    : "Otros barberos con hueco ese día: " + libres);
            recargarBarberos();
        }, e -> { });
    }
}
