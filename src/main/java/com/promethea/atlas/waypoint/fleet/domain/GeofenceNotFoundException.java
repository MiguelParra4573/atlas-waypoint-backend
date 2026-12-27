package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class GeofenceNotFoundException extends NotFoundException {
    public GeofenceNotFoundException(UUID id) {
        super("Esta geocerca no existe o fue eliminada.", id);
    }
}
