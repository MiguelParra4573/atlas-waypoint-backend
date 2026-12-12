package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class VehicleNotAvailableException extends ConflictException {

    public VehicleNotAvailableException(UUID vehicleId) {
        super("El vehículo " + vehicleId + " no está disponible para asignación");
    }
}
