package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.Polygon;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record GeofenceResponse(
        UUID id,
        String name,
        List<VertexDto> polygon,
        @Nullable Integer speedLimitKmh,
        boolean active,
        boolean fleetWide,
        OffsetDateTime createdAt,
        String purpose) {
    public static GeofenceResponse desde(Geofence geocerca, Polygon poligono) {
        return new GeofenceResponse(
                geocerca.id(),
                geocerca.name(),
                poligono.vertices().stream().map(VertexDto::desde).toList(),
                geocerca.speedLimitKmh(),
                geocerca.active(),
                geocerca.fleetWide(),
                geocerca.createdAt(),
                geocerca.purpose().name());
    }
}
