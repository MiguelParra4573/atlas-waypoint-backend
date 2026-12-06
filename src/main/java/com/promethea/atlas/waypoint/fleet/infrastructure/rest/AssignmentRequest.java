package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record AssignmentRequest(@NotNull UUID vehicleId, @Nullable OffsetDateTime startedAt) {}
