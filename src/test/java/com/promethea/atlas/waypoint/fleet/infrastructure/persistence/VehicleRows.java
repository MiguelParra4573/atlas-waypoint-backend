package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import org.jspecify.annotations.Nullable;

/**
 * Filas de vehículo para preparar datos en las pruebas de repositorio, que necesitan un vehículo
 * guardado por la clave foránea. Las pruebas trabajan con la fila y no con el dominio: prueban la
 * tabla, no las reglas.
 */
public final class VehicleRows {

    private VehicleRows() {}

    /** Fila nueva en {@code IDLE}, sin id ni auditoría: los pone la base al insertar. */
    public static VehicleRow nueva(String plate, String type, @Nullable Integer capacityKg) {
        return new VehicleRow(
                null,
                plate,
                type,
                capacityKg,
                VehicleStatus.IDLE,
                false,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    /** Copia de la fila con otro estado, para preparar un vehículo retirado o en mantenimiento. */
    public static VehicleRow conEstado(VehicleRow fila, VehicleStatus estado) {
        return new VehicleRow(
                fila.id(),
                fila.plate(),
                fila.type(),
                fila.capacityKg(),
                estado,
                fila.picoPlacaExento(),
                fila.picoPlacaMotivo(),
                fila.picoPlacaExentoHasta(),
                fila.createdAt(),
                fila.createdBy(),
                fila.updatedBy(),
                fila.updatedAt());
    }
}
