package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class GpsDeviceInactiveException extends ConflictException {

    public GpsDeviceInactiveException(UUID id, String imei) {
        super("El GPS " + imei + " está dado de baja. Reactívalo para usarlo.", id);
    }
}
