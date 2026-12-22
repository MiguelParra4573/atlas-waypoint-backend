package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

/** Alta de tipo de vehículo. El código se recorta y pasa a mayúsculas antes de validarse. */
public record VehicleTypeRequest(
        @NotBlank @Pattern(
                        regexp = "^[A-Z0-9_]{2,20}$",
                        message = "Código: 2 a 20 caracteres A-Z, 0-9 o _")
                String code,
        @NotBlank @Size(max = 120) String name) {

    public VehicleTypeRequest {
        code = code == null ? null : code.strip().toUpperCase(Locale.ROOT);
        name = name == null ? null : name.strip();
    }
}
