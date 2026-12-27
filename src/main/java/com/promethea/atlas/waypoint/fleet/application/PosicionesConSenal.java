package com.promethea.atlas.waypoint.fleet.application;

import reactor.core.publisher.Flux;

/**
 * Puerto de salida: dónde está ahora cada vehículo que sigue dando señal. Lo implementa telemetry,
 * que es quien sabe cuándo una posición ya es vieja.
 */
public interface PosicionesConSenal {

    /**
     * La última posición de cada vehículo que no esté dado de baja, sin contar las que ya son
     * viejas. Una sola consulta para toda la flota.
     */
    Flux<Posicion> deLaFlota();

    record Posicion(double lat, double lon) {}
}
