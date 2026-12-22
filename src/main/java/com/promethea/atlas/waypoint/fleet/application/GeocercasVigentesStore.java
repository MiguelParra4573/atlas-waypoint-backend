package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import java.util.UUID;
import reactor.core.publisher.Flux;

/**
 * Puerto de salida: las geocercas que vigilan a un vehículo, para P14. No se agrega a {@link
 * GeofenceStore}: es otra pregunta, de otro proceso.
 */
public interface GeocercasVigentesStore {

    /**
     * Las geocercas activas asignadas al vehículo en {@code vehicle_geofence}, más las activas con
     * {@code fleet_wide = true} (G-WPT-029). Vacío si no le aplica ninguna.
     */
    Flux<Geofence> vigentesPara(UUID vehicleId);
}
