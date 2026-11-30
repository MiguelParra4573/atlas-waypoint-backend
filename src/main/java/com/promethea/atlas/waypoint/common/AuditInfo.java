package com.promethea.atlas.waypoint.common;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record AuditInfo(
        @Nullable OffsetDateTime createdAt,
        @Nullable UUID createdBy,
        @Nullable OffsetDateTime updatedAt,
        @Nullable UUID updatedBy) {

    public static AuditInfo vacia() {
        return new AuditInfo(null, null, null, null);
    }
}
