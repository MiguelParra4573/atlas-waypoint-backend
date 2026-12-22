package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import java.util.List;
import java.util.UUID;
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

    private final List<AlertRule> reglas;
    private final AlertStore alertas;
    private final PublicadorDeAlertas publicador;
    private final AlertasProperties propiedades;
    private final AlertService servicio;

    public DeteccionDeAlertas(
            List<AlertRule> reglas,
            AlertStore alertas,
            PublicadorDeAlertas publicador,
            AlertasProperties propiedades,
            AlertService servicio) {
        this.reglas = reglas;
        this.alertas = alertas;
        this.publicador = publicador;
        this.propiedades = propiedades;
        this.servicio = servicio;
    }

    /**
     * Pasa la posición por todas las reglas, una tras otra. Si la regla encuentra la condición,
     * registra la candidata; si no, pregunta si la condición cesó y, de ser así, cierra la alerta
     * abierta de ese tipo en la misma evaluación (G-WPT-037).
     *
     * <p>{@code NO_SIGNAL} no nace aquí sino del barrido periódico ({@link DeteccionDeSinSenal},
     * G-WPT-036); aquí solo cesa, cuando llega cualquier posición.
     */
    public Mono<Void> evaluar(PosicionEvaluada posicion) {
        return Flux.fromIterable(reglas).concatMap(regla -> aplicar(regla, posicion)).then();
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
     * lastSeenAt}) sin publicar; si no, crea una nueva. Solo {@code RESOLVED} libera la
     * deduplicación (G-WPT-037): la cierra {@link #aplicar} al cesar la condición.
     */
    Mono<Void> registrar(Candidata candidata) {
        return alertas.buscarAbierta(candidata.vehicleId(), candidata.type())
                .flatMap(abierta -> alertas.guardar(abierta).thenReturn(Boolean.TRUE))
                .defaultIfEmpty(Boolean.FALSE)
                .flatMap(repetida -> repetida ? Mono.empty() : crear(candidata));
    }

    /**
     * Crea la alerta y la publica. Si dos lecturas llegan a la vez, la segunda choca con el índice
     * único y se trata como repetición de la que ganó.
     *
     * <p>G-WPT-035: sin severidad configurada para el tipo, la alerta no se crea. G-WPT-046: si
     * publicar falla después de guardar, la alerta queda sin publicar. G-WPT-023: el empuje al sink
     * del SSE.
     */
    private Mono<Void> crear(Candidata candidata) {
        AlertSeverity severidad = propiedades.severidades().get(candidata.type());
        if (severidad == null) {
            return Mono.empty();
        }
        UUID entrega = candidata.deliveryId();
        Alert nueva =
                entrega != null
                        ? Alert.deEntrega(candidata.vehicleId(), entrega, severidad)
                        : Alert.nueva(candidata.vehicleId(), candidata.type(), severidad);
        return alertas.guardar(nueva)
                .flatMap(publicador::publicar)
                .onErrorResume(
                        DuplicateKeyException.class,
                        error ->
                                alertas.buscarAbierta(candidata.vehicleId(), candidata.type())
                                        .flatMap(abierta -> alertas.guardar(abierta).then()));
    }
}
