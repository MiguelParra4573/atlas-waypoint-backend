package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.AlertaDelVehiculo;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Una alerta en la respuesta de {@code GET /vehicles/{id}/alerts}. */
public record VehicleAlertResponse(
        UUID id,
        String type,
        String severity,
        String status,
        OffsetDateTime triggeredAt,
        @Nullable OffsetDateTime resolvedAt,
        @Nullable UUID ruleId,
        @Nullable String ruleName) {

    public static VehicleAlertResponse desde(AlertaDelVehiculo alerta) {
        return new VehicleAlertResponse(
                alerta.id(),
                alerta.type(),
                alerta.severity(),
                alerta.status(),
                alerta.triggeredAt(),
                alerta.resolvedAt(),
                alerta.ruleId(),
                alerta.ruleName());
    }
}
