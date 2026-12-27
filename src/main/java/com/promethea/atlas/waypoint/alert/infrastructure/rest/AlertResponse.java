package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Una alerta en la respuesta de la API. El controlador nunca devuelve la entidad {@code Alert}. */
public record AlertResponse(
        UUID id,
        UUID vehicleId,
        @Nullable UUID deliveryId,
        String type,
        String severity,
        String status,
        @Nullable OffsetDateTime triggeredAt,
        @Nullable OffsetDateTime lastSeenAt,
        @Nullable UUID acknowledgedBy,
        @Nullable OffsetDateTime acknowledgedAt,
        @Nullable OffsetDateTime resolvedAt,
        @Nullable UUID ruleId,
        @Nullable String ruleName) {

    public static AlertResponse desde(Alert alerta) {
        return new AlertResponse(
                Objects.requireNonNull(alerta.id()),
                alerta.vehicleId(),
                alerta.deliveryId(),
                alerta.type().name(),
                alerta.severity().name(),
                alerta.status().name(),
                alerta.triggeredAt(),
                alerta.lastSeenAt(),
                alerta.acknowledgedBy(),
                alerta.acknowledgedAt(),
                alerta.resolvedAt(),
                alerta.ruleId(),
                alerta.ruleName());
    }
}
