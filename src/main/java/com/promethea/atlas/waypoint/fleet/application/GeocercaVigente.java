package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import java.util.Set;
import java.util.UUID;

/**
 * Una geocerca activa y los vehículos que la tienen asignada. En las globales ({@code fleetWide})
 * la lista no cuenta: vigilan a todos.
 */
public record GeocercaVigente(Geofence geocerca, Set<UUID> vehiculos) {

    public GeocercaVigente {
        vehiculos = Set.copyOf(vehiculos);
    }
}
