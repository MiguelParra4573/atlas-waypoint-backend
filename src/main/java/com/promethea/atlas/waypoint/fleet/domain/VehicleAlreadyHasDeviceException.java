package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class VehicleAlreadyHasDeviceException extends ConflictException {

    public VehicleAlreadyHasDeviceException(UUID vehicleId) {
        super("El vehículo " + vehicleId + " ya tiene otro dispositivo GPS activo");
    }
}
