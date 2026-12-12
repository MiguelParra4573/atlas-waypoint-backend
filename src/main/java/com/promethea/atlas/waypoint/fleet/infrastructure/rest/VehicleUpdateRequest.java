package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record VehicleUpdateRequest(
        @NotBlank @Size(max = 30) String type, @Nullable @PositiveOrZero Integer capacityKg) {}
