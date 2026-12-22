package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class GpsDeviceNotFoundException extends NotFoundException {

    public GpsDeviceNotFoundException(UUID id) {
        super("No existe un dispositivo GPS con el id " + id);
    }
}
