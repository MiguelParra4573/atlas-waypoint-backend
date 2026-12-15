package com.promethea.atlas.waypoint.delivery.application;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Lo que este módulo necesita de una posición del vehículo: dónde y cuándo. No es la entidad {@code
 * Position} de telemetry, que delivery no puede importar.
 *
 * @param ts hora del dispositivo: es la hora real de salida o de llegada que se registra
 */
public record PosicionDeVehiculo(UUID vehicleId, OffsetDateTime ts, double lat, double lon) {}
