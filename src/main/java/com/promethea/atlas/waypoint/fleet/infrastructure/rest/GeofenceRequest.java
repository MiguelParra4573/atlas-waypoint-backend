package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record GeofenceRequest(
        @NotBlank @Size(max = 100) String name,
        @Valid @NotNull List<VertexDto> polygon,
        @Nullable @Positive Integer speedLimitKmh,
        @Nullable Boolean fleetWide) {

    public List<Vertex> vertices() {
        return polygon.stream().map(v -> new Vertex(v.lat(), v.lon())).toList();
    }

    public boolean esGlobal() {
        return Boolean.TRUE.equals(fleetWide);
    }
}
