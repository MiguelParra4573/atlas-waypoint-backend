package com.promethea.atlas.waypoint.security.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RoleUpdateRequest(
        @NotBlank @Size(max = 60) @Pattern(regexp = "(?s)^$|.*\\p{L}.*", message = "debe tener al menos una letra")
                String name,
        @NotBlank @Size(min = 1, max = 120) String description,
        @NotEmpty List<@NotBlank String> permissions) {

    /** Recorta antes de validar: los espacios de los bordes no cuentan para el nombre. */
    public RoleUpdateRequest {
        name = name == null ? null : name.strip();
    }
}
