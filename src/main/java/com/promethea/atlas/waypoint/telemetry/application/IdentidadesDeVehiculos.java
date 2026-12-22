package com.promethea.atlas.waypoint.telemetry.application;

import reactor.core.publisher.Flux;

/**
 * Puerto de salida: placa y estado de todos los vehículos. Lo implementa un adaptador SQL, para que
 * {@code telemetry} no dependa del módulo {@code fleet}.
 */
public interface IdentidadesDeVehiculos {

    Flux<IdentidadDeVehiculo> todas();
}
