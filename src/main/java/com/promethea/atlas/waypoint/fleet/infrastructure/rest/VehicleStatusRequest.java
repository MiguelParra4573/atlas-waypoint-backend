package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotNull;

public record VehicleStatusRequest(@NotNull VehicleStatusDto status) {}
