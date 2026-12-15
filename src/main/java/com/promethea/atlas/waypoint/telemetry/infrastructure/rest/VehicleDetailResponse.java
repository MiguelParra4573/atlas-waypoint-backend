package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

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
        @Nullable String driverName) {

    /*
    ESQUELETO · VehicleDetailResponse
    Ya está    Los componentes.
    Orden      1 desde.
    Terminaste VehicleDetailControllerTests pasa entera. Al terminar, borra este comentario.

    1 · desde
    Firma     public static VehicleDetailResponse desde(DetalleDeVehiculo detalle)
    Tipo      Fábrica estática.
    Hace      Copia los datos de detalle.ficha(); de ultimaPosicion, entrega y conductor solo si no
              son nulos, y null en cada campo si lo son.
    Pista     Una variable local por cada parte nula (Position p = detalle.ultimaPosicion()) y
              después p == null ? null : p.ts(): NullAway acepta eso y no un acceso directo.
    */
}
