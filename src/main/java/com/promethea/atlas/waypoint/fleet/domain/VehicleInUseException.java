package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class VehicleInUseException extends ConflictException {

    public VehicleInUseException(String placa) {
        super(
                "El vehículo "
                        + placa
                        + " tiene entregas en tránsito. Reasígnalas y vuelve a intentarlo.");
    }
}
