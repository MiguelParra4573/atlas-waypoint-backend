package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class DeviceAssignedToOtherVehicleException extends ConflictException {

    public DeviceAssignedToOtherVehicleException(UUID id) {
        super("El dispositivo " + id + " ya está asignado a otro vehículo: libérelo primero");
    }
}
