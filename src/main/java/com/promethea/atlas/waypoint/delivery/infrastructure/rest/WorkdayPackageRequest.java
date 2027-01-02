package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.application.EdicionDeJornada.PaqueteSuelto;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * Un paquete para una jornada en borrador, que pone el día y el vehículo. Sus datos llegan como
 * texto y los valida el servicio, igual que los de una fila de {@link WorkdayPreviewRequest}.
 */
public record WorkdayPackageRequest(
        @NotNull(message = "envía la versión de la ruta") Integer version,
        @Nullable String code,
        @Nullable String recipient,
        @Nullable String address,
        @Nullable String cargoKg,
        @Nullable String windowStart,
        @Nullable String windowEnd,
        @Nullable String lat,
        @Nullable String lon) {

    PaqueteSuelto paquete() {
        return new PaqueteSuelto(
                code, recipient, address, cargoKg, windowStart, windowEnd, lat, lon);
    }
}
