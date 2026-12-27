package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class DeliveryWindowTemplateNotFoundException extends NotFoundException {
    public DeliveryWindowTemplateNotFoundException(UUID id) {
        super("Esta plantilla de ventana no existe o fue eliminada.", id);
    }
}
