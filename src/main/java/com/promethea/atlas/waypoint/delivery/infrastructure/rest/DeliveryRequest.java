package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Alta de entrega. El origen es {@code originLocationId} o {@code originCenterId}; la ventana son
 * {@code plannedStart} y {@code plannedEnd}, o bien {@code windowTemplateId} con {@code date}
 * (fecha local de America/Guayaquil). Las combinaciones inválidas las rechaza el servicio con 422.
 */
public record DeliveryRequest(
        @Nullable UUID originLocationId,
        @Nullable UUID originCenterId,
        @NotNull UUID destinationLocationId,
        @Nullable OffsetDateTime plannedStart,
        @Nullable OffsetDateTime plannedEnd,
        @Nullable UUID windowTemplateId,
        @Nullable LocalDate date,
        @NotNull @Positive Integer cargoKg) {}
