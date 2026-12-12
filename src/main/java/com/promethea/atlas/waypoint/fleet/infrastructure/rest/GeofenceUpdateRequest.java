package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record GeofenceUpdateRequest(
        @Valid @NotNull List<VertexDto> polygon, @Nullable @Positive Integer speedLimitKmh) {

    public List<Vertex> vertices() {
        return polygon.stream().map(v -> new Vertex(v.lat(), v.lon())).toList();
    }
}
