package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.OffsetDateTime;
import java.util.UUID;

public record DeliveryRequest(
        @NotNull UUID originLocationId,
        @NotNull UUID destinationLocationId,
        @NotNull OffsetDateTime plannedStart,
        @NotNull OffsetDateTime plannedEnd,
        @NotNull @Positive Integer cargoKg) {}
