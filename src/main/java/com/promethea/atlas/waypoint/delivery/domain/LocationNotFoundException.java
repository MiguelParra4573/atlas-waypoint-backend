package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class LocationNotFoundException extends NotFoundException {
    public LocationNotFoundException(UUID id) {
        super("No existe el punto de entrega con id " + id);
    }
}
