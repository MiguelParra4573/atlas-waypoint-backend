package com.promethea.atlas.waypoint.telemetry.domain;

import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** Vértice de una {@link Route}. El orden lo da {@code seq}, único dentro de la ruta. */
@Table("route_point")
public record RoutePoint(
        @Id @Nullable UUID id, UUID routeId, int seq, BigDecimal lat, BigDecimal lon) {

    public static RoutePoint nuevo(UUID routeId, int seq, BigDecimal lat, BigDecimal lon) {
        return new RoutePoint(null, routeId, seq, lat, lon);
    }
}
