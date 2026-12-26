package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.common.validacion.NombrePersona;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record UserRequest(
        @NotBlank @Size(max = 254) @Pattern(
                        regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s.]+$",
                        message = "debe ser un correo válido, por ejemplo nombre@dominio.com")
                String email,
        @NotBlank @Size(min = 1, max = 120) @NombrePersona String fullName,
        @NotBlank String role) {

    /** Normaliza antes de validar: el correo va en minúsculas y sin espacios en los bordes. */
    public UserRequest {
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        fullName = fullName == null ? null : fullName.trim();
    }
}
