package com.promethea.atlas.waypoint.telemetry.application;

import java.time.OffsetDateTime;
import java.util.UUID;

/** El conductor asignado hoy al vehículo, leído de {@code driver_assignment} y {@code driver}. */
public record ConductorActual(UUID driverId, String fullName, OffsetDateTime desde) {}
