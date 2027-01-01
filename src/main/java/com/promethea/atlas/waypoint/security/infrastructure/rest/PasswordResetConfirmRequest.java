package com.promethea.atlas.waypoint.security.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** La política de la contraseña es la misma de {@link PasswordChangeRequest}. */
public record PasswordResetConfirmRequest(
        @NotBlank @Size(max = 100) String token,
        @NotBlank @Size(min = 12, max = 72, message = "debe tener entre 12 y 72 caracteres") @Pattern(
                        regexp = "^(?=.*\\p{Lu})(?=.*\\p{Ll})(?=.*\\d).*$",
                        message = "debe incluir mayúscula, minúscula y dígito")
                String newPassword) {

    @Override
    public String toString() {
        return "PasswordResetConfirmRequest[***]";
    }
}
