package com.promethea.atlas.waypoint.security.application;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Una sesión que todavía se puede renovar: la familia de refresh tokens que nació en un inicio de
 * sesión.
 *
 * @param id el de la familia
 * @param startedAt cuando se inició sesión
 * @param lastActivityAt la última vez que se emitió un token en ella
 * @param expiresAt cuando deja de servir si no se renueva
 */
public record SesionVigente(
        UUID id,
        OffsetDateTime startedAt,
        OffsetDateTime lastActivityAt,
        OffsetDateTime expiresAt,
        @Nullable String ip,
        @Nullable String userAgent) {}
