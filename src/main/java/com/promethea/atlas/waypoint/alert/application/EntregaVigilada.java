package com.promethea.atlas.waypoint.alert.application;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Lo que {@code DELIVERY_DELAYED} necesita de la entrega activa de un vehículo.
 *
 * @param entregada true si ya está {@code DELIVERED}: una entrega entregada nunca está retrasada
 */
public record EntregaVigilada(UUID deliveryId, OffsetDateTime plannedEnd, boolean entregada) {}
