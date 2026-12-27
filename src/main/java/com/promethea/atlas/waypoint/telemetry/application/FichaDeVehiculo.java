package com.promethea.atlas.waypoint.telemetry.application;

import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lo que el panel muestra de un vehículo, sin su posición: datos del maestro, su entrega activa y
 * su conductor actual. Las dos últimas son nulas si no tiene (criterio 6 de P12).
 */
public record FichaDeVehiculo(
        UUID vehicleId,
        String plate,
        String type,
        @Nullable BigDecimal capacityKg,
        String status,
        @Nullable EntregaActual entrega,
        @Nullable ConductorActual conductor,
        @Nullable ExencionDeFicha exencion) {

    /** Ficha de un vehículo sin exención. */
    public FichaDeVehiculo(
            UUID vehicleId,
            String plate,
            String type,
            @Nullable BigDecimal capacityKg,
            String status,
            @Nullable EntregaActual entrega,
            @Nullable ConductorActual conductor) {
        this(vehicleId, plate, type, capacityKg, status, entrega, conductor, null);
    }
}
