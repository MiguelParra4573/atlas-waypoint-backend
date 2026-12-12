package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class DeliveryNotAssignableException extends ConflictException {

    public DeliveryNotAssignableException(UUID id, DeliveryStatus estado) {
        super(
                "La entrega "
                        + id
                        + " está en estado "
                        + estado
                        + ": solo se asigna vehículo a una entrega PENDING");
    }
}
