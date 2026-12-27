package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class VehicleAlreadyHasDeviceException extends ConflictException {

    public VehicleAlreadyHasDeviceException(UUID vehicleId) {
        super("Este vehículo ya tiene otro GPS activo.", vehicleId);
    }

    public VehicleAlreadyHasDeviceException(UUID vehicleId, String placa) {
        super("El vehículo " + placa + " ya tiene otro GPS activo.", vehicleId);
    }
}
