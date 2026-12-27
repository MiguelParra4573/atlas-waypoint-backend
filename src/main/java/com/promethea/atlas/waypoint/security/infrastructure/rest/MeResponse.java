package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.application.Profile;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record MeResponse(
        UUID id,
        String email,
        String fullName,
        String role,
        String roleName,
        String roleDescription,
        @Nullable String phone,
        @Nullable String jobTitle,
        @Nullable String document,
        @Nullable OffsetDateTime lastLoginAt) {

    public static MeResponse desde(Profile perfil) {
        return new MeResponse(
                Objects.requireNonNull(perfil.user().id()),
                perfil.user().email(),
                perfil.user().fullName(),
                perfil.role().code(),
                perfil.role().name(),
                perfil.role().description(),
                perfil.user().phone(),
                perfil.user().jobTitle(),
                perfil.user().document(),
                perfil.user().lastLoginAt());
    }

    /** Sin la cédula ni el teléfono, para que no terminen en un log. */
    @Override
    public String toString() {
        return "MeResponse[id=%s, role=%s]".formatted(id, role);
    }
}
