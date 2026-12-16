package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.UltimaPosicion;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Un marcador del mapa: la última posición de un vehículo, tal como la recibe el frontend. */
public record UltimaPosicionResponse(
        UUID vehicleId,
        OffsetDateTime ts,
        BigDecimal lat,
        BigDecimal lon,
        @Nullable BigDecimal speedKmh,
        @Nullable Short headingDeg) {

    public static UltimaPosicionResponse desde(UltimaPosicion posicion) {
        return new UltimaPosicionResponse(
                posicion.vehicleId(),
                posicion.ts(),
                posicion.lat(),
                posicion.lon(),
                posicion.speedKmh(),
                posicion.headingDeg());
    }
}
