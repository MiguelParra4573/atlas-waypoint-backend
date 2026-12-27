package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lo mínimo de un vehículo operativo para elegirlo al asignar una entrega.
 *
 * @param recibeEntregas la misma regla que aplica la asignación
 */
public record VehiculoElegible(
        UUID id,
        String plate,
        String type,
        String status,
        @Nullable Integer capacityKg,
        boolean recibeEntregas) {

    static VehiculoElegible de(Vehicle vehiculo) {
        return new VehiculoElegible(
                Objects.requireNonNull(vehiculo.id()),
                vehiculo.plate(),
                vehiculo.type(),
                vehiculo.status().name(),
                vehiculo.capacityKg(),
                vehiculo.puedeRecibirEntregas());
    }
}
