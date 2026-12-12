package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class DeliveryNotFoundException extends NotFoundException {

    public DeliveryNotFoundException(UUID id) {
        super("La entrega " + id + " no existe");
    }
}
