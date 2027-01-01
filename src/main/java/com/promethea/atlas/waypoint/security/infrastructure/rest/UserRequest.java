package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.common.validacion.Cedula;
import com.promethea.atlas.waypoint.common.validacion.Cedulas;
import com.promethea.atlas.waypoint.common.validacion.Celular;
import com.promethea.atlas.waypoint.common.validacion.Celulares;
import com.promethea.atlas.waypoint.common.validacion.NombrePersona;
import com.promethea.atlas.waypoint.security.application.DatosDeUsuario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

public record UserRequest(
        @NotBlank @Size(max = 254) @Pattern(
                        regexp = "^[^@\\s]+@[^@\\s.]+(\\.[^@\\s.]+)+$",
                        message = "debe ser un correo válido, por ejemplo nombre@dominio.com")
                String email,
        @NotBlank @Size(min = 1, max = 120) @NombrePersona String fullName,
        @NotBlank String role,
        @Celular @Nullable String phone,
        @Size(max = 80) @Pattern(
                        regexp = "[^\\p{Cc}]*",
                        message = "El cargo no admite saltos de línea ni tabulaciones")
                @Nullable String jobTitle,
        @Cedula @Nullable String document) {

    /**
     * Normaliza antes de validar: el correo va en minúsculas y sin espacios en los bordes, y un
     * campo opcional en blanco queda sin valor.
     */
    public UserRequest {
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        fullName = fullName == null ? null : fullName.trim();
        phone = Celulares.normalizarONulo(phone);
        jobTitle = jobTitle == null || jobTitle.isBlank() ? null : jobTitle.strip();
        document = Cedulas.normalizarONulo(document);
    }

    DatosDeUsuario datos() {
        return new DatosDeUsuario(email, fullName, phone, jobTitle, document);
    }

    /** Sin la cédula ni el teléfono, para que no terminen en un log. */
    @Override
    public String toString() {
        return "UserRequest[email=%s, role=%s]".formatted(email, role);
    }
}
