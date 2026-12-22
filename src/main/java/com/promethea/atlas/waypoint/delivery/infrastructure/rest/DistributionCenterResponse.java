package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record DistributionCenterResponse(
        UUID id,
        String name,
        BigDecimal lat,
        BigDecimal lon,
        @Nullable String address,
        boolean active) {

    public static DistributionCenterResponse desde(DistributionCenter centro) {
        return new DistributionCenterResponse(
                Objects.requireNonNull(centro.id()),
                centro.name(),
                centro.lat(),
                centro.lon(),
                centro.address(),
                centro.active());
    }
}
