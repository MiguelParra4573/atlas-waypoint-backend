package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record AssignmentResponse(
        UUID id,
        UUID driverId,
        UUID vehicleId,
        OffsetDateTime startedAt,
        @Nullable OffsetDateTime endedAt) {

    public static AssignmentResponse desde(DriverAssignment assignment) {
        return new AssignmentResponse(
                assignment.id(),
                assignment.driverId(),
                assignment.vehicleId(),
                assignment.startedAt(),
                assignment.endedAt());
    }
}
