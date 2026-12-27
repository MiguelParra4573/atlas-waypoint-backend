package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record GeofenceRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull List<@Valid VertexDto> polygon,
        @Nullable @Min(5) @Max(200) Integer speedLimitKmh,
        @Nullable Boolean fleetWide,
        @Nullable @Pattern(
                        regexp = "DELIVERY|SLOW_ZONE|RISK|DEPOT|OTHER",
                        message = "El propósito no es válido")
                String purpose) {

    public GeofenceRequest {
        name = name == null ? null : name.strip();
    }

    public List<Vertex> vertices() {
        return polygon.stream().map(v -> new Vertex(v.lat(), v.lon())).toList();
    }

    public boolean esGlobal() {
        return Boolean.TRUE.equals(fleetWide);
    }
}
