package com.promethea.atlas.waypoint.delivery.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida hacia la máquina de estados del vehículo (G-WPT-016): el ciclo de la entrega es
 * quien produce las transiciones IDLE y ACTIVE. Ambas son condicionales al estado actual: un
 * vehículo en MAINTENANCE o DECOMMISSIONED no se toca.
 */
public interface EstadoDelVehiculo {

    /** IDLE a ACTIVE; devuelve si cambió. */
    Mono<Boolean> activarSiLibre(UUID vehicleId);

    /** ACTIVE a IDLE; devuelve si cambió. */
    Mono<Boolean> liberarSiActivo(UUID vehicleId);
}
