package com.promethea.atlas.waypoint.delivery.infrastructure.outbox;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.FailureReason;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * El mensaje de {@code deliveries.events}, tal como lo define {@code deliveries.events.v2.json}:
 * los campos de la respuesta de la API más el tipo de evento.
 */
record EntregaEvento(
        int schemaVersion,
        String eventType,
        UUID id,
        @Nullable UUID vehicleId,
        DeliveryStatus status,
        UUID originLocationId,
        UUID destinationLocationId,
        OffsetDateTime plannedStart,
        OffsetDateTime plannedEnd,
        @Nullable Integer cargoKg,
        @Nullable OffsetDateTime actualArrivalAt,
        @Nullable FailureReason failureReason) {

    static final int VERSION = 2;
    static final String TIPO = "DELIVERY_STATUS_CHANGED";

    static EntregaEvento de(Delivery entrega) {
        return new EntregaEvento(
                VERSION,
                TIPO,
                Objects.requireNonNull(entrega.id(), "la entrega debe estar guardada"),
                entrega.vehicleId(),
                entrega.status(),
                entrega.originLocationId(),
                entrega.destinationLocationId(),
                entrega.plannedStart(),
                entrega.plannedEnd(),
                entrega.cargoKg(),
                entrega.actualArrivalAt(),
                entrega.failureReason());
    }
}
