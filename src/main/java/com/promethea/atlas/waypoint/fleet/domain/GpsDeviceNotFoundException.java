package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class GpsDeviceNotFoundException extends NotFoundException {

    public GpsDeviceNotFoundException(UUID id) {
        super("Este GPS no existe o fue eliminado.", id);
    }
}
