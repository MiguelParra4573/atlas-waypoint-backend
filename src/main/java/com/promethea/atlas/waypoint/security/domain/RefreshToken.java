package com.promethea.atlas.waypoint.security.domain;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("refresh_token")
public record RefreshToken(
        @Id @Nullable UUID id,
        UUID userId,
        UUID familyId,
        String tokenHash,
        OffsetDateTime expiresAt,
        @Nullable OffsetDateTime usedAt,
        @Nullable OffsetDateTime revokedAt,
        @Nullable String ip,
        @Nullable String userAgent,
        @CreatedDate @Nullable OffsetDateTime createdAt) {

    public static RefreshToken deSesionNueva(
            UUID userId, String tokenHash, OffsetDateTime expiresAt, OrigenDeSesion origen) {
        return new RefreshToken(
                null,
                userId,
                UUID.randomUUID(),
                tokenHash,
                expiresAt,
                null,
                null,
                origen.ip(),
                origen.userAgent(),
                null);
    }

    /** El que reemplaza a este en la misma sesión; hereda el origen. */
    public RefreshToken siguiente(String tokenHash, OffsetDateTime expiresAt) {
        return new RefreshToken(
                null,
                this.userId,
                this.familyId,
                tokenHash,
                expiresAt,
                null,
                null,
                this.ip,
                this.userAgent,
                null);
    }

    public boolean vigente(OffsetDateTime ahora) {
        return this.usedAt == null && this.revokedAt == null && ahora.isBefore(this.expiresAt);
    }
}
