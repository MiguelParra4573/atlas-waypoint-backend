package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Cuerpo de {@code PUT /gps-devices/{id}/vehicle}. */
public record GpsDeviceVehicleRequest(@NotNull UUID vehicleId) {}
