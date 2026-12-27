package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.application.VehiculoElegible;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Un vehículo para elegir al asignar una entrega.
 *
 * @param acceptsDeliveries falso si la asignación lo rechazaría por su estado; la carga frente a
 *     {@code capacityKg} depende de cada entrega
 */
public record AssignableVehicleResponse(
        UUID id,
        String plate,
        String type,
        String typeName,
        String status,
        @Nullable Integer capacityKg,
        boolean acceptsDeliveries) {

    static AssignableVehicleResponse desde(VehiculoElegible vehiculo) {
        return new AssignableVehicleResponse(
                vehiculo.id(),
                vehiculo.plate(),
                vehiculo.type(),
                vehiculo.typeName(),
                vehiculo.status(),
                vehiculo.capacityKg(),
                vehiculo.recibeEntregas());
    }
}
