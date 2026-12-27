package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Caso de uso de P14: evalúa las reglas con cada posición y crea una alerta por episodio.
 *
 * <p>La deduplicación va en dos capas: el caso de uso pregunta si ya hay una abierta, y el índice
 * único parcial de la base lo garantiza aunque dos lecturas lleguen a la vez.
 */
@Service
public class DeteccionDeAlertas {

    private static final Logger LOG = LoggerFactory.getLogger(DeteccionDeAlertas.class);

    private final List<AlertRule> reglas;
    private final AlertStore alertas;
    private final AlertService servicio;
    private final ReglasDeAlerta reglasDeAlerta;
    private final DeteccionPorRegla porRegla;
    private final DatosDeVehiculos vehiculos;
    private final Clock reloj;

    public DeteccionDeAlertas(
            List<AlertRule> reglas,
            AlertStore alertas,
            AlertService servicio,
            ReglasDeAlerta reglasDeAlerta,
            DeteccionPorRegla porRegla,
            DatosDeVehiculos vehiculos,
            Clock reloj) {
        this.reglas = reglas;
        this.alertas = alertas;
        this.servicio = servicio;
        this.reglasDeAlerta = reglasDeAlerta;
        this.porRegla = porRegla;
        this.vehiculos = vehiculos;
        this.reloj = reloj;
    }

    /**
     * Pasa la posición por todas las reglas, una tras otra. Si la regla encuentra la condición,
     * registra la candidata; si no, pregunta si la condición cesó y, de ser así, cierra la alerta
     * abierta de ese tipo en la misma evaluación (G-WPT-037).
     *
     * <p>{@code NO_SIGNAL} no nace aquí sino del barrido periódico ({@link DeteccionDeSinSenal},
     * G-WPT-036); aquí solo cesa, cuando llega cualquier posición.
     *
     * <p>Después van las reglas propias de zona y fuera de horario ({@link DeteccionPorRegla}).
     *
     * <p>De un vehículo dado de baja no se evalúa nada.
     */
    public Mono<Void> evaluar(PosicionEvaluada posicion) {
        return dadoDeBaja(posicion).flatMap(baja -> baja ? Mono.empty() : evaluarReglas(posicion));
    }

    /**
     * Con la caché de vehículos, para no consultar la base por posición. Sin el dato se sigue:
     * {@link AlertService#crear} vuelve a comprobarlo contra la base.
     */
    private Mono<Boolean> dadoDeBaja(PosicionEvaluada posicion) {
        LocalDate fecha = posicion.ts().atZoneSameInstant(Feriado.ZONA).toLocalDate();
        return Mono.defer(() -> vehiculos.vehiculo(posicion.vehicleId(), fecha))
                .map(vehiculo -> !vehiculo.operativo())
                .defaultIfEmpty(false)
                .onErrorResume(
                        error -> {
                            LOG.warn("No se pudo leer el vehículo {}", posicion.vehicleId(), error);
                            return Mono.just(false);
                        });
    }

    private Mono<Void> evaluarReglas(PosicionEvaluada posicion) {
        Mono<Void> propias = Mono.defer(() -> porRegla.evaluar(posicion));
        // Un fallo de las de fábrica no deja sin evaluar las de zona y horario, y sale después.
        return Flux.fromIterable(reglas)
                .concatMap(regla -> aplicar(regla, posicion))
                .then()
                .onErrorResume(error -> propias.then(Mono.error(error)))
                .then(propias);
    }

    private Mono<Void> aplicar(AlertRule regla, PosicionEvaluada posicion) {
        return regla.evaluar(posicion)
                .flatMap(candidata -> registrar(candidata).thenReturn(Boolean.TRUE))
                .hasElement()
                .flatMap(
                        hubo ->
                                hubo
                                        ? Mono.<Void>empty()
                                        : regla.cesa(posicion)
                                                .filter(cesa -> cesa)
                                                .flatMap(
                                                        cesa ->
                                                                servicio.resolverAbierta(
                                                                        posicion.vehicleId(),
                                                                        regla.tipo())));
    }

    /**
     * Si ya hay una alerta abierta del mismo vehículo y tipo, la repite (refresca {@code
     * lastSeenAt} y, en {@code SPEEDING}, sube la velocidad si es mayor y el límite es el mismo)
     * sin publicar; si no, crea una nueva. Solo {@code RESOLVED} libera la deduplicación
     * (G-WPT-037): la cierra {@link #aplicar} al cesar la condición.
     */
    Mono<Void> registrar(Candidata candidata) {
        return alertas.buscarAbierta(candidata.vehicleId(), candidata.type())
                .flatMap(abierta -> repetir(abierta, candidata).thenReturn(Boolean.TRUE))
                .defaultIfEmpty(Boolean.FALSE)
                .flatMap(repetida -> repetida ? Mono.empty() : crear(candidata));
    }

    /** Sin guardar la fila entera: reabriría una alerta que otro resolvió entretanto. */
    private Mono<Void> repetir(Alert abierta, Candidata candidata) {
        UUID id = Objects.requireNonNull(abierta.id());
        OffsetDateTime ahora = OffsetDateTime.now(reloj);
        Double medida = candidata.motivo().measuredValue();
        Double limite = candidata.motivo().thresholdValue();
        return candidata.type() == AlertType.SPEEDING && medida != null && limite != null
                ? alertas.refrescarSubiendoMedida(id, ahora, medida, limite)
                : alertas.refrescar(id, ahora);
    }

    /**
     * Crea la alerta, con su evento en el outbox en la misma transacción (T01). Si dos lecturas
     * llegan a la vez, la segunda choca con el índice único, no deja nada y se trata como
     * repetición de la que ganó.
     *
     * <p>P18: la severidad sale de la regla vigente para el vehículo, y una regla desactivada no
     * crea alertas (las abiertas siguen su ciclo). Si la regla es propia, la alerta guarda su
     * nombre; la deduplicación sigue siendo por vehículo y tipo.
     */
    private Mono<Void> crear(Candidata candidata) {
        return reglasDeAlerta
                .vigente(candidata.type(), candidata.vehicleId())
                .filter(ReglaDeAlerta::enabled)
                .flatMap(regla -> crear(candidata, regla));
    }

    private Mono<Void> crear(Candidata candidata, ReglaDeAlerta regla) {
        UUID entrega = candidata.deliveryId();
        Alert sinNombre =
                entrega != null
                        ? Alert.deEntrega(candidata.vehicleId(), entrega, regla.severity())
                        : Alert.nueva(candidata.vehicleId(), candidata.type(), regla.severity());
        Alert nueva = sinNombre.conNombreDeRegla(regla.name()).conMotivo(candidata.motivo());
        return servicio.crear(nueva)
                .then()
                .onErrorResume(
                        DuplicateKeyException.class,
                        error ->
                                alertas.buscarAbierta(candidata.vehicleId(), candidata.type())
                                        .flatMap(abierta -> repetir(abierta, candidata)));
    }
}
