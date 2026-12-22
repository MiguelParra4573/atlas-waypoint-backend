package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.application.DriverConVehiculo;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Conductor con su vehículo asignado hoy: {@code vehicleId} y {@code plate} nulos si no tiene. */
public record DriverResponse(
        UUID id,
        String fullName,
        @Nullable String document,
        OffsetDateTime createdAt,
        boolean active,
        @Nullable UUID vehicleId,
        @Nullable String plate) {

    public static DriverResponse desde(DriverConVehiculo vista) {
        var driver = vista.driver();
        return new DriverResponse(
                driver.id(),
                driver.fullName(),
                driver.document(),
                driver.createdAt(),
                driver.active(),
                vista.vehicleId(),
                vista.plate());
    }
}
