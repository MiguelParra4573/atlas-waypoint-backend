package com.promethea.atlas.waypoint.telemetry.domain;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Ruta predefinida que recorre el simulador. No pertenece al dominio de entregas: una entrega tiene
 * su propio origen y destino, independientes de la ruta por la que se mueve el vehículo.
 */
@Table("route")
public record Route(@Id @Nullable UUID id, String name, boolean active) {

    public static Route nueva(String name) {
        return new Route(null, name, true);
    }
}
