package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** El mensaje de {@code alerts.events}, tal como lo define {@code alerts.events.v1.json}. */
record AlertaCreadaEvent(
        int schemaVersion,
        UUID alertId,
        UUID vehicleId,
        AlertType type,
        AlertSeverity severity,
        OffsetDateTime triggeredAt,
        @Nullable UUID deliveryId) {

    private static final int VERSION = 1;

    static AlertaCreadaEvent de(Alert alerta) {
        return new AlertaCreadaEvent(
                VERSION,
                Objects.requireNonNull(alerta.id(), "la alerta debe estar guardada"),
                alerta.vehicleId(),
                alerta.type(),
                alerta.severity(),
                Objects.requireNonNull(alerta.triggeredAt(), "la alerta debe estar guardada"),
                alerta.deliveryId());
    }
}
