package com.promethea.atlas.waypoint.telemetry.application;

import java.util.UUID;
import reactor.core.publisher.Flux;

/**
 * Puerto de salida: las alertas de un vehículo para el panel (etapa 6 de P12). Se lee con SQL y no
 * con el repositorio de alert, que dependerá de telemetry (P14): evita un ciclo entre módulos.
 */
public interface AlertasPorVehiculo {

    /** Abiertas y cerradas, de la más nueva a la más vieja por triggered_at. */
    Flux<AlertaDelVehiculo> delVehiculo(UUID vehicleId);
}
