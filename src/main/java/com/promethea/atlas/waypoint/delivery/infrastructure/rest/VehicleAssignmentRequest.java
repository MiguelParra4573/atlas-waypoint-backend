package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record VehicleAssignmentRequest(@NotNull UUID vehicleId) {}
