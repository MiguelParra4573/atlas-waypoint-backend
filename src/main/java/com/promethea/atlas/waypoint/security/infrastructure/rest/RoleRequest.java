package com.promethea.atlas.waypoint.security.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RoleRequest(
        @NotBlank @Size(max = 20) String code,
        @NotBlank @Size(max = 120) String description,
        @NotNull List<@NotBlank String> permissions) {}
