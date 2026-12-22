package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

/** La alerta no existe. Sale como 404. */
public class AlertNotFoundException extends NotFoundException {
    public AlertNotFoundException(UUID id) {
        super("No existe una alerta con el id " + id);
    }
}
