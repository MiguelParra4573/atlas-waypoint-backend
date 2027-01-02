package com.promethea.atlas.waypoint.delivery.domain;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Un paquete dentro de su jornada. En la base es una entrega con código (G-WPT-053); su destino es
 * la ubicación de la parada.
 *
 * @param deliveryId nulo antes de guardar
 * @param attempt número de intento: sube al reprogramar uno no entregado, con el mismo código
 * @param loaded si consta que subió al vehículo
 */
public record WorkdayPackage(
        @Nullable UUID deliveryId,
        String code,
        int attempt,
        String recipient,
        int cargoKg,
        OffsetDateTime windowStart,
        OffsetDateTime windowEnd,
        DeliveryStatus status,
        @Nullable FailureReason failureReason,
        boolean loaded) {

    public WorkdayPackage {
        if (!windowEnd.isAfter(windowStart)) {
            throw new InvalidDeliveryWindowException(windowStart, windowEnd);
        }
    }

    public static WorkdayPackage nuevo(
            String code,
            int attempt,
            String recipient,
            int cargoKg,
            OffsetDateTime windowStart,
            OffsetDateTime windowEnd) {
        return new WorkdayPackage(
                null,
                code,
                attempt,
                recipient,
                cargoKg,
                windowStart,
                windowEnd,
                DeliveryStatus.PENDING,
                null,
                false);
    }
}
