package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import jakarta.validation.constraints.NotNull;

/** Cuerpo del PATCH de baja o reactivación: {@code {"active": false}}. */
public record ActivoRequest(@NotNull(message = "active es obligatorio") Boolean active) {}
