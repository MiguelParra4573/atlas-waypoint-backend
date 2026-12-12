package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record DriverRequest(
        @NotBlank @Size(max = 120) String fullName, @Size(max = 30) @Nullable String document) {}
