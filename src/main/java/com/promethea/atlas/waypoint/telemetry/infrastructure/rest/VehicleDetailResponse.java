package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.ConductorActual;
import com.promethea.atlas.waypoint.telemetry.application.DetalleDeVehiculo;
import com.promethea.atlas.waypoint.telemetry.application.EntregaActual;
import com.promethea.atlas.waypoint.telemetry.application.ExencionDeFicha;
import com.promethea.atlas.waypoint.telemetry.application.FichaDeVehiculo;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Respuesta de {@code GET /vehicles/{id}/detail}. Lo que falta viene nulo y no hace fallar la
 * respuesta: un vehículo sin telemetría, sin entrega o sin conductor es un caso válido.
 *
 * @param lastPositionAt la hora de la última posición: la pantalla la muestra, porque puede ser de
 *     hace horas (V-WPT-13)
 */
public record VehicleDetailResponse(
        UUID id,
        String plate,
        String type,
        String typeName,
        @Nullable BigDecimal capacityKg,
        String status,
        @Nullable OffsetDateTime lastPositionAt,
        @Nullable BigDecimal lat,
        @Nullable BigDecimal lon,
        @Nullable BigDecimal speedKmh,
        @Nullable Short headingDeg,
        @Nullable UUID deliveryId,
        @Nullable String deliveryStatus,
        @Nullable UUID driverId,
        @Nullable String driverName,
        @Nullable ExencionDeFicha picoPlacaExemption) {

    public static VehicleDetailResponse desde(DetalleDeVehiculo detalle) {
        FichaDeVehiculo ficha = detalle.ficha();
        Position p = detalle.ultimaPosicion();
        EntregaActual entrega = ficha.entrega();
        ConductorActual conductor = ficha.conductor();
        return new VehicleDetailResponse(
                ficha.vehicleId(),
                ficha.plate(),
                ficha.type(),
                ficha.typeName(),
                ficha.capacityKg(),
                ficha.status(),
                p == null ? null : p.ts(),
                p == null ? null : p.lat(),
                p == null ? null : p.lon(),
                p == null ? null : p.speedKmh(),
                p == null ? null : p.headingDeg(),
                entrega == null ? null : entrega.id(),
                entrega == null ? null : entrega.status(),
                conductor == null ? null : conductor.driverId(),
                conductor == null ? null : conductor.fullName(),
                ficha.exencion());
    }
}
