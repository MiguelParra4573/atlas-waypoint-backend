package com.promethea.atlas.waypoint.simulator.infrastructure.kafka;

import com.promethea.atlas.waypoint.simulator.domain.Lectura;
import java.time.Instant;
import java.util.UUID;

/**
 * El mensaje de {@code telemetry.raw}, versión 1. Su contrato está en {@code
 * backend/contracts/events/telemetry/telemetry.raw.v1.json}: un cambio de forma sube {@code
 * schemaVersion} y escribe un contrato nuevo, nunca edita este.
 *
 * @param ts hora del dispositivo, no la de envío: la ingesta descarta duplicados por {@code
 *     (vehicleId, ts)}
 */
public record TelemetryEvent(
        int schemaVersion,
        UUID vehicleId,
        Instant ts,
        double lat,
        double lon,
        double speedKmh,
        double headingDeg) {

    public static final int VERSION = 1;

    /** La lectura es del dominio y no sabe de versiones de mensaje; el evento sí. */
    public static TelemetryEvent desde(Lectura lectura) {
        return new TelemetryEvent(
                VERSION,
                lectura.vehicleId(),
                lectura.ts(),
                lectura.lat(),
                lectura.lon(),
                lectura.speedKmh(),
                lectura.headingDeg());
    }
}
