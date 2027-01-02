package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import org.jspecify.annotations.Nullable;

/** El motivo llega como texto para que uno desconocido sea un 422 en su campo y no un 400. */
public record DeliveryFailureRequest(@Nullable String reason) {}
