package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.Polygon;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

public record GeofencePageResponse(List<GeofenceResponse> items, int page, int size, long total) {
    public static GeofencePageResponse desde(
            PagedResult<Geofence> result,
            Function<Geofence, Polygon> poligono,
            Map<UUID, Integer> vehiculosDentro) {
        return new GeofencePageResponse(
                result.items().stream()
                        .map(
                                geocerca ->
                                        GeofenceResponse.desde(
                                                geocerca,
                                                poligono.apply(geocerca),
                                                vehiculosDentro.get(geocerca.id())))
                        .toList(),
                result.page(),
                result.size(),
                result.total());
    }
}
