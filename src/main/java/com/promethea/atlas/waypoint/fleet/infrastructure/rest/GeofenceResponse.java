package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.Polygon;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Una geocerca como la ve la API.
 *
 * @param vehiclesInside vehículos dentro ahora; solo en el listado y en las activas, nulo en lo
 *     demás
 */
public record GeofenceResponse(
        UUID id,
        String name,
        List<VertexDto> polygon,
        @Nullable Integer speedLimitKmh,
        boolean active,
        boolean fleetWide,
        OffsetDateTime createdAt,
        String purpose,
        @Nullable Integer vehiclesInside) {
    public static GeofenceResponse desde(Geofence geocerca, Polygon poligono) {
        return desde(geocerca, poligono, null);
    }

    public static GeofenceResponse desde(
            Geofence geocerca, Polygon poligono, @Nullable Integer vehiclesInside) {
        return new GeofenceResponse(
                geocerca.id(),
                geocerca.name(),
                poligono.vertices().stream().map(VertexDto::desde).toList(),
                geocerca.speedLimitKmh(),
                geocerca.active(),
                geocerca.fleetWide(),
                geocerca.createdAt(),
                geocerca.purpose().name(),
                vehiclesInside);
    }
}
