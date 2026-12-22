package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.MarcadorDeFlota;
import com.promethea.atlas.waypoint.telemetry.application.UltimaPosicion;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Un marcador del mapa: la última posición de un vehículo, con su placa y su estado, tal como la
 * recibe el frontend. Placa y estado son nulos si el vehículo ya no está en el catálogo.
 */
public record UltimaPosicionResponse(
        UUID vehicleId,
        OffsetDateTime ts,
        BigDecimal lat,
        BigDecimal lon,
        @Nullable BigDecimal speedKmh,
        @Nullable Short headingDeg,
        @Nullable String plate,
        @Nullable String status) {

    public static UltimaPosicionResponse desde(MarcadorDeFlota marcador) {
        UltimaPosicion posicion = marcador.posicion();
        return new UltimaPosicionResponse(
                posicion.vehicleId(),
                posicion.ts(),
                posicion.lat(),
                posicion.lon(),
                posicion.speedKmh(),
                posicion.headingDeg(),
                marcador.plate(),
                marcador.status());
    }
}
