package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/** Todas las paradas de la jornada, en el orden nuevo. */
public record StopOrderRequest(
        @NotNull(message = "envía la versión de la ruta") Integer version,
        @NotNull(message = "envía las paradas en su nuevo orden") List<UUID> stopIds) {}
