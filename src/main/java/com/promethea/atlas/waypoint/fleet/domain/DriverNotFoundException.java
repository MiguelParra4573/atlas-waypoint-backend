package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class DriverNotFoundException extends NotFoundException {
    public DriverNotFoundException(UUID id) {
        super("Este conductor no existe o fue eliminado.", id);
    }
}
