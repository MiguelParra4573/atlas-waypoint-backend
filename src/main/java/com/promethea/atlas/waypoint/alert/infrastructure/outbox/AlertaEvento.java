package com.promethea.atlas.waypoint.alert.infrastructure.outbox;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * El mensaje de {@code alerts.events}, tal como lo define {@code alerts.events.v5.json}: la alerta
 * entera, con el tipo de evento que lo causó. La placa no va: la agrega quien consume, que conoce
 * los vehículos.
 */
record AlertaEvento(
        int schemaVersion,
        String eventType,
        UUID id,
        UUID vehicleId,
        @Nullable UUID deliveryId,
        AlertType type,
        AlertSeverity severity,
        AlertStatus status,
        OffsetDateTime triggeredAt,
        OffsetDateTime lastSeenAt,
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

    static final int VERSION = 5;

    static AlertaEvento de(Alert alerta) {
        MotivoDeAlerta motivo = alerta.motivo();
        PuntoGeo punto = motivo.punto();
        return new AlertaEvento(
                VERSION,
                tipoDeEvento(alerta.status()),
                Objects.requireNonNull(alerta.id(), "la alerta debe estar guardada"),
                alerta.vehicleId(),
                alerta.deliveryId(),
                alerta.type(),
                alerta.severity(),
                alerta.status(),
                Objects.requireNonNull(alerta.triggeredAt(), "la alerta debe estar guardada"),
                Objects.requireNonNull(alerta.lastSeenAt(), "la alerta debe estar guardada"),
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

    /** El estado en que queda la alerta dice qué pasó: nueva, reconocida o resuelta. */
    static String tipoDeEvento(AlertStatus estado) {
        return switch (estado) {
            case ACTIVE -> "ALERT_CREATED";
            case ACKNOWLEDGED -> "ALERT_ACKNOWLEDGED";
            case RESOLVED -> "ALERT_RESOLVED";
        };
    }
}
