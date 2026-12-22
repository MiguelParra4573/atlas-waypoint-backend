package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class DeliveryWindowTemplateNotFoundException extends NotFoundException {
    public DeliveryWindowTemplateNotFoundException(UUID id) {
        super("No existe la plantilla de ventana con id " + id);
    }
}
