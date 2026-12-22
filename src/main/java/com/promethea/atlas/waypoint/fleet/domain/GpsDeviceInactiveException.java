package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class GpsDeviceInactiveException extends ConflictException {

    public GpsDeviceInactiveException(UUID id) {
        super("El dispositivo " + id + " está dado de baja y no se puede asignar");
    }
}
