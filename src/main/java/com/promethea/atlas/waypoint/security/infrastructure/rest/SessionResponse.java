package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.application.SesionVigente;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record SessionResponse(
        UUID id,
        OffsetDateTime startedAt,
        OffsetDateTime lastActivityAt,
        OffsetDateTime expiresAt,
        @Nullable String ip,
        @Nullable String userAgent) {
    public static SessionResponse desde(SesionVigente sesion) {
        return new SessionResponse(
                sesion.id(),
                sesion.startedAt(),
                sesion.lastActivityAt(),
                sesion.expiresAt(),
                sesion.ip(),
                sesion.userAgent());
    }
}
