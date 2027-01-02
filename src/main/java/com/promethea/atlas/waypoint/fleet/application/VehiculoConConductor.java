package com.promethea.atlas.waypoint.fleet.application;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Un vehículo, también si está dado de baja, con quien lo conduce ahora.
 *
 * @param recibeEntregas la misma regla que aplica la asignación
 * @param driverName nulo si no tiene conductor asignado
 */
public record VehiculoConConductor(
        UUID id,
        String plate,
        @Nullable Integer capacityKg,
        boolean recibeEntregas,
        @Nullable String driverName) {}
