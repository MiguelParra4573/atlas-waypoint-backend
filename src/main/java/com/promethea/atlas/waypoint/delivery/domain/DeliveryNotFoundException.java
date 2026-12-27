package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class DeliveryNotFoundException extends NotFoundException {

    public DeliveryNotFoundException(UUID id) {
        super("Esta entrega no existe o fue eliminada.", id);
    }
}
