package com.promethea.atlas.waypoint.telemetry.application;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Una alerta del vehículo para el panel lateral (etapa 6 de P12), leída de la tabla {@code alert}.
 * Tipo, severidad y estado son el texto de sus columnas: telemetry no importa clases de alert.
 */
public record AlertaDelVehiculo(
        UUID id,
        String type,
        String severity,
        String status,
        OffsetDateTime triggeredAt,
        @Nullable OffsetDateTime resolvedAt,
        @Nullable UUID ruleId,
        @Nullable String ruleName,
        Motivo motivo) {

    /** Por qué y dónde se abrió; todo nulo en las alertas anteriores a guardarlo. */
    public record Motivo(
            @Nullable Double measuredValue,
            @Nullable Double thresholdValue,
            @Nullable String zoneName,
            @Nullable Double lat,
            @Nullable Double lon) {}
}
