package com.promethea.atlas.waypoint.alert.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Puerto de salida: los tipos de vehículo, que son de fleet. */
public interface TiposDeVehiculo {

    /** El código del tipo de ese vehículo; vacío si no existe. */
    Mono<String> delVehiculo(UUID vehicleId);

    /** Si el catálogo tiene ese código, dado de baja o no. */
    Mono<Boolean> existe(String codigo);
}
