package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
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
        @Nullable String ruleName,
        @Nullable Double measuredValue,
        @Nullable Double thresholdValue,
        @Nullable String zoneName,
        @Nullable Double lat,
        @Nullable Double lon) {

    public static AlertResponse desde(Alert alerta) {
        MotivoDeAlerta motivo = alerta.motivo();
        PuntoGeo punto = motivo.punto();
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
                alerta.ruleName(),
                motivo.measuredValue(),
                motivo.thresholdValue(),
                motivo.zoneName(),
                punto == null ? null : punto.lat(),
                punto == null ? null : punto.lon());
    }
}
