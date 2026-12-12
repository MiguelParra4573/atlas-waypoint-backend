package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class GeofenceNotFoundException extends NotFoundException {
    public GeofenceNotFoundException(UUID id) {
        super("No existe la geocerca con id " + id);
    }
}
