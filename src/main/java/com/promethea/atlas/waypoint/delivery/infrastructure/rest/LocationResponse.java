package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.domain.Location;
import java.math.BigDecimal;
import java.util.UUID;

public record LocationResponse(
        UUID id, String name, BigDecimal lat, BigDecimal lon, int radiusM, boolean active) {
    public static LocationResponse desde(Location punto) {
        return new LocationResponse(
                punto.id(),
                punto.name(),
                punto.lat(),
                punto.lon(),
                punto.radiusM(),
                punto.active());
    }
}
