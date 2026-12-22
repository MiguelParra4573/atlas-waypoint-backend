package com.promethea.atlas.waypoint.security.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(
        @NotBlank @Size(max = 72) String currentPassword,
        @NotBlank @Size(min = 12, max = 72, message = "debe tener entre 12 y 72 caracteres") @Pattern(
                        regexp = "^(?=.*\\p{Lu})(?=.*\\p{Ll})(?=.*\\d).*$",
                        message = "debe incluir mayúscula, minúscula y dígito")
                String newPassword) {

    @Override
    public String toString() {
        return "PasswordChangeRequest[***]";
    }
}
