package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record DeliveryResponse(
        UUID id,
        @Nullable UUID vehicleId,
        UUID originLocationId,
        UUID destinationLocationId,
        OffsetDateTime plannedStart,
        OffsetDateTime plannedEnd,
        @Nullable Integer cargoKg,
        String status,
        @Nullable OffsetDateTime actualArrivalAt) {

    public static DeliveryResponse desde(Delivery entrega) {
        return new DeliveryResponse(
                Objects.requireNonNull(entrega.id()),
                entrega.vehicleId(),
                entrega.originLocationId(),
                entrega.destinationLocationId(),
                entrega.plannedStart(),
                entrega.plannedEnd(),
                entrega.cargoKg(),
                entrega.status().name(),
                entrega.actualArrivalAt());
    }
}
