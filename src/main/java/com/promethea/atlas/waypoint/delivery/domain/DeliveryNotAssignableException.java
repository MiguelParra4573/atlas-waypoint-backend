package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class DeliveryNotAssignableException extends ConflictException {

    public DeliveryNotAssignableException(UUID id, DeliveryStatus estado) {
        super(
                "Solo se puede asignar vehículo a una entrega pendiente. Esta entrega está "
                        + NombresDeEstado.de(estado)
                        + ".",
                id);
    }
}
