package com.promethea.atlas.waypoint.delivery.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Puerto de salida: la última posición conocida de un vehículo, que es de telemetry. */
public interface UltimaPosicion {

    /** La posición de {@code ts} más reciente; vacío si el vehículo nunca publicó una. */
    Mono<PosicionDeVehiculo> de(UUID vehicleId);
}
