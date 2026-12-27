package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Los datos completos de un usuario: lo de la lista y la cédula. */
public record UserDetailResponse(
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
        @Nullable OffsetDateTime temporaryPasswordExpiresAt,
        @Nullable String document) {
    public static UserDetailResponse desde(AppUser usuario) {
        return new UserDetailResponse(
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
                usuario.temporaryPasswordExpiresAt(),
                usuario.document());
    }

    @Override
    public String toString() {
        return "UserDetailResponse[id=%s, role=%s, active=%s]".formatted(id, role, active);
    }
}
