package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import jakarta.validation.constraints.NotNull;

/** La versión de la jornada que se leyó: si ya cambió, la petición se rechaza con 409. */
public record WorkdayVersionRequest(
        @NotNull(message = "envía la versión de la jornada") Integer version) {}
