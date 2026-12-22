package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Edición de tipo de vehículo: el código no cambia, solo el nombre. */
public record VehicleTypeUpdateRequest(@NotBlank @Size(max = 120) String name) {

    public VehicleTypeUpdateRequest {
        name = name == null ? null : name.strip();
    }
}
