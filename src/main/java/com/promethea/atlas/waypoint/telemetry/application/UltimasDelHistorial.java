package com.promethea.atlas.waypoint.telemetry.application;

import reactor.core.publisher.Flux;

public interface UltimasDelHistorial {

    Flux<UltimaPosicion> ultimaPorVehiculo();
}
