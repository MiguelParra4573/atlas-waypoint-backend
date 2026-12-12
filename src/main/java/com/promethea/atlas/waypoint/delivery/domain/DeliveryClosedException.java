package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class DeliveryClosedException extends ConflictException {

    public DeliveryClosedException(UUID id) {
        super("La entrega " + id + " ya está cerrada (DELIVERED) y no admite otro vehículo");
    }
}
