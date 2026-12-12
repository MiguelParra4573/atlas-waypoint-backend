package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class VehicleInUseException extends ConflictException {

    public VehicleInUseException(String vehicleId) {
        super(
                "El vehículo "
                        + vehicleId
                        + " tiene entregas en tránsito. Reasignarlas antes de reintentar.");
    }
}
