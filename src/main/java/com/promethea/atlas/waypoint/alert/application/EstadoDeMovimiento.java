package com.promethea.atlas.waypoint.alert.application;

import java.time.Instant;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: desde cuándo no se mueve un vehículo bajo una regla {@code OFF_HOURS}. Vive en
 * Redis, como las ventanas de {@link EstadoDeVentanas}.
 */
public interface EstadoDeMovimiento {

    /** Anota que se movía en ese momento; queda el más reciente. */
    Mono<Void> movimiento(UUID vehicleId, UUID ruleId, Instant momento);

    /** El último movimiento anotado; si no había ninguno, anota {@code ahora} y lo devuelve. */
    Mono<Instant> quietoDesde(UUID vehicleId, UUID ruleId, Instant ahora);

    /** El último movimiento anotado, sin escribir nada; vacío si no hay. */
    Mono<Instant> ultimoMovimiento(UUID vehicleId, UUID ruleId);
}
