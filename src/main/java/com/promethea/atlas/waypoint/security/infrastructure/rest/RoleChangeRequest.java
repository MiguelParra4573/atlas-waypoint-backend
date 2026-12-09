package com.promethea.atlas.waypoint.security.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;

public record RoleChangeRequest(@NotBlank String role) {}
