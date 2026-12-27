package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class DeviceAssignedToOtherVehicleException extends ConflictException {

    public DeviceAssignedToOtherVehicleException(UUID id, String imei) {
        super("El GPS " + imei + " ya está asignado a otro vehículo. Libéralo primero.", id);
    }
}
