package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Un usuario tal como sale en las listas: sin la cédula. */
public record UserResponse(
        UUID id,
        String email,
        String fullName,
        String role,
        boolean active,
        @Nullable OffsetDateTime createdAt,
        @Nullable String phone,
        @Nullable String jobTitle,
        @Nullable OffsetDateTime lastLoginAt,
        boolean mustChangePassword,
        @Nullable OffsetDateTime temporaryPasswordExpiresAt) {
    public static UserResponse desde(AppUser usuario) {
        return new UserResponse(
                Objects.requireNonNull(usuario.id()),
                usuario.email(),
                usuario.fullName(),
                usuario.role(),
                usuario.active(),
                usuario.createdAt(),
                usuario.phone(),
                usuario.jobTitle(),
                usuario.lastLoginAt(),
                usuario.mustChangePassword(),
                usuario.temporaryPasswordExpiresAt());
    }

    @Override
    public String toString() {
        return "UserResponse[id=%s, role=%s, active=%s]".formatted(id, role, active);
    }
}
