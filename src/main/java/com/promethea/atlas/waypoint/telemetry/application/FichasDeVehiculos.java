package com.promethea.atlas.waypoint.telemetry.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: los datos del panel de un vehículo, sin su posición (etapa 1 de P12). Es un
 * modelo de lectura que telemetry resuelve con SQL para no depender de fleet ni de delivery.
 */
public interface FichasDeVehiculos {

    /** La ficha, con entrega y conductor nulos si no tiene; vacío si el vehículo no existe. */
    Mono<FichaDeVehiculo> buscar(UUID vehicleId);
}
