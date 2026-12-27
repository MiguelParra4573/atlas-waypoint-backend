package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record VehicleResponse(
        UUID id,
        String plate,
        String type,
        @Nullable Integer capacityKg,
        VehicleStatusDto status,
        @Nullable ExemptionDto picoPlacaExemption,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static VehicleResponse desde(Vehicle vehicle) {
        return new VehicleResponse(
                vehicle.id(),
                vehicle.plate(),
                vehicle.type(),
                vehicle.capacityKg(),
                VehicleStatusDto.desde(vehicle.status()),
                ExemptionDto.desde(vehicle.exencion()),
                vehicle.auditoria().createdAt(),
                vehicle.auditoria().updatedAt());
    }
}
