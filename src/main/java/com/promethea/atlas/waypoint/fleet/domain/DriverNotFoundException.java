package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class DriverNotFoundException extends NotFoundException {
    public DriverNotFoundException(UUID id) {
        super("No existe un conductor con el id " + id);
    }
}
