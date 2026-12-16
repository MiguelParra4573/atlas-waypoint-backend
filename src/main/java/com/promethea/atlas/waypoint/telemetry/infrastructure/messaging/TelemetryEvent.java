package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import com.promethea.atlas.waypoint.telemetry.domain.MensajeInvalidoException;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * El mensaje de {@code telemetry.raw}, tal como llega. El contrato es {@code
 * contracts/events/telemetry/telemetry.raw.v1.json}; lo publica el simulador (P08). Los componentes
 * son {@code @Nullable} porque el JSON puede venir incompleto: validarlo es la etapa 2.
 */
public record TelemetryEvent(
        @Nullable Integer schemaVersion,
        @Nullable UUID vehicleId,
        @Nullable Instant ts,
        @Nullable Double lat,
        @Nullable Double lon,
        @Nullable Double speedKmh,
        @Nullable Double headingDeg) {

    /** La única versión que esta ingesta entiende. */
    public static final int VERSION_SOPORTADA = 1;

    public Position aPosicion() {
        if (schemaVersion() == null || schemaVersion() != VERSION_SOPORTADA) {
            throw new MensajeInvalidoException(
                    "Versión de esquema no soportada: " + schemaVersion());
        }
        if (vehicleId() == null) {
            throw new MensajeInvalidoException("Falta vehicleId");
        }
        if (ts() == null) {
            throw new MensajeInvalidoException("Falta ts");
        }
        if (lat() == null) {
            throw new MensajeInvalidoException("Falta lat");
        }
        if (lon() == null) {
            throw new MensajeInvalidoException("Falta lon");
        }

        return Position.deTelemetria(
                vehicleId(),
                ts().atOffset(ZoneOffset.UTC),
                BigDecimal.valueOf(lat()),
                BigDecimal.valueOf(lon()),
                speedKmh() != null ? BigDecimal.valueOf(speedKmh()) : null,
                headingDeg() != null ? (short) Math.round(headingDeg()) : null);
    }
}
