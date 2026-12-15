package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record UserResponse(
        UUID id,
        String email,
        String fullName,
        String role,
        boolean active,
        @Nullable OffsetDateTime createdAt) {
    public static UserResponse desde(AppUser usuario) {
        return new UserResponse(
                usuario.id(),
                usuario.email(),
                usuario.fullName(),
                usuario.role(),
                usuario.active(),
                usuario.createdAt());
    }
}
