package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

/** Se intenta asignar o cerrar un paquete como si fuera una entrega suelta: 409. */
public class PackageManagedByWorkdayException extends ConflictException {

    public PackageManagedByWorkdayException(UUID id) {
        super(
                "Esta entrega es un paquete de una jornada. Su vehículo y su resultado se cambian"
                        + " desde la jornada.",
                id);
    }
}
