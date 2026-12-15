package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import java.time.Instant;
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

    /*
    ESQUELETO · TelemetryEvent
    Ya está    Los componentes y VERSION_SOPORTADA.
    Orden      1 aPosicion.
    Terminaste TelemetryEventTests pasa entera. Al terminar, borra este comentario.

    1 · aPosicion
    Firma     public Position aPosicion()
    Devuelve  La Position lista para guardar. MensajeInvalidoException si falta un campo
              obligatorio o la versión no es VERSION_SOPORTADA.
    Hace      1. Si schemaVersion no es VERSION_SOPORTADA, MensajeInvalidoException con la versión.
              2. Si vehicleId, ts, lat o lon son nulos, MensajeInvalidoException con el campo.
              3. Devuelve Position.deTelemetria con:
                 - ts.atOffset(ZoneOffset.UTC);
                 - BigDecimal.valueOf(lat) y BigDecimal.valueOf(lon);
                 - speedKmh con BigDecimal.valueOf si no es nulo, o null;
                 - headingDeg redondeado a Short con (short) Math.round(headingDeg), o null.
    Ojo       La columna heading_deg es smallint: sin el redondeo, 359,6 se guardaría como 359.
    */
}
