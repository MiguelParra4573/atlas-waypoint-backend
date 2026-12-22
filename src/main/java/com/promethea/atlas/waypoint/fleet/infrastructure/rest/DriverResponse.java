package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.Driver;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record DriverResponse(
        UUID id,
        String fullName,
        @Nullable String document,
        OffsetDateTime createdAt,
        boolean active) {

    public static DriverResponse desde(Driver driver) {
        return new DriverResponse(
                driver.id(),
                driver.fullName(),
                driver.document(),
                driver.createdAt(),
                driver.active());
    }
}
