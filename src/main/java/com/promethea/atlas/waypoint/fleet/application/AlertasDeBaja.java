package com.promethea.atlas.waypoint.fleet.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: cerrar las alertas de un vehículo que se da de baja. Lo implementa alert, que
 * ya depende de fleet; llamarlo desde aquí al revés sería un ciclo entre módulos.
 */
public interface AlertasDeBaja {

    /** Participa en la transacción de quien llama: si falla, la baja tampoco queda. */
    Mono<Void> cerrar(UUID vehicleId);
}
