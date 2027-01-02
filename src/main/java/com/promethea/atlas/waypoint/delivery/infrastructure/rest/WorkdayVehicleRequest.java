package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record WorkdayVehicleRequest(
        @NotNull(message = "envía la versión de la ruta") Integer version,
        @NotNull(message = "elige el vehículo") UUID vehicleId) {}
