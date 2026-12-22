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

    public DeteccionDeAlertas(
            List<AlertRule> reglas,
            AlertStore alertas,
            PublicadorDeAlertas publicador,
            AlertasProperties propiedades) {
        this.reglas = reglas;
        this.alertas = alertas;
        this.publicador = publicador;
        this.propiedades = propiedades;
    }

    /**
     * Pasa la posición por todas las reglas, una tras otra, y registra cada candidata.
     *
     * <p>Sin decidir G-WPT-036: {@code NO_SIGNAL} llega con la expiración del TTL en Redis, no con
     * una posición, y no hay disparador decidido; cuando lo haya, llamará a {@code registrar}.
     */
    public Mono<Void> evaluar(PosicionEvaluada posicion) {
        return Flux.fromIterable(reglas)
                .concatMap(regla -> regla.evaluar(posicion))
                .concatMap(this::registrar)
                .then();
    }

    /**
     * Si ya hay una alerta abierta del mismo vehículo y tipo, la repite (refresca {@code
     * lastSeenAt}) sin publicar; si no, crea una nueva.
     *
     * <p>Sin decidir G-WPT-037: quién pasa la alerta a {@code RESOLVED} al cesar la condición. Sin
     * eso, el siguiente episodio se toma como repetición del anterior.
     */
    private Mono<Void> registrar(Candidata candidata) {
        return alertas.buscarAbierta(candidata.vehicleId(), candidata.type())
                .flatMap(abierta -> alertas.guardar(abierta).thenReturn(Boolean.TRUE))
                .defaultIfEmpty(Boolean.FALSE)
                .flatMap(repetida -> repetida ? Mono.empty() : crear(candidata));
    }

    /**
     * Crea la alerta y la publica. Si dos lecturas llegan a la vez, la segunda choca con el índice
     * único y se trata como repetición de la que ganó.
     *
     * <p>Sin decidir G-WPT-035: sin severidad configurada para el tipo, la alerta no se crea.
     * G-WPT-046: si publicar falla después de guardar, la alerta queda sin publicar. G-WPT-023: el
     * empuje al sink del SSE.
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
