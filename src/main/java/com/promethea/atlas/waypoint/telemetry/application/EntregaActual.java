package com.promethea.atlas.waypoint.telemetry.application;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * La entrega activa del vehículo, leída de la tabla {@code delivery}: telemetry no importa clases
 * de delivery. {@code status} es el texto de la columna.
 */
public record EntregaActual(
        UUID id, String status, OffsetDateTime plannedStart, OffsetDateTime plannedEnd) {}
