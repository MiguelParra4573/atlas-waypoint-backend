package com.promethea.atlas.waypoint.fleet.application;

import reactor.core.publisher.Flux;

/**
 * Puerto de salida: las geocercas que vigilan a la flota, para P14. No se agrega a {@link
 * GeofenceStore}: es otra pregunta, de otro proceso.
 */
public interface GeocercasVigentesStore {

    /**
     * Todas las geocercas activas, cada una con los vehículos de {@code vehicle_geofence}. Las que
     * tienen {@code fleet_wide = true} vigilan a toda la flota (G-WPT-029).
     */
    Flux<GeocercaVigente> vigentes();
}
