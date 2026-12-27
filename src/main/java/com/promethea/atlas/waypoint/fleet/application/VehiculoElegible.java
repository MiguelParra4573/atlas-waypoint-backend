package com.promethea.atlas.waypoint.fleet.application;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lo mínimo de un vehículo operativo para elegirlo al asignar una entrega.
 *
 * @param typeName nombre del tipo en el catálogo; si no está, su código
 * @param recibeEntregas la misma regla que aplica la asignación
 */
public record VehiculoElegible(
        UUID id,
        String plate,
        String type,
        String typeName,
        String status,
        @Nullable Integer capacityKg,
        boolean recibeEntregas) {}
