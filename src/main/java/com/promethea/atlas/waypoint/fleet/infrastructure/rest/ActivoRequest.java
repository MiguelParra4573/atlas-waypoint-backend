package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotNull;

/** Cuerpo de {@code PATCH}: dar de baja ({@code false}) o reactivar ({@code true}). */
public record ActivoRequest(@NotNull Boolean active) {}
