package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record VehicleAvailability(UUID id, boolean recibeEntregas, @Nullable Integer capacityKg) {

    public static VehicleAvailability desde(Vehicle vehicle) {
        return new VehicleAvailability(
                java.util.Objects.requireNonNull(vehicle.id()),
                vehicle.puedeRecibirEntregas(),
                vehicle.capacityKg());
    }
}
