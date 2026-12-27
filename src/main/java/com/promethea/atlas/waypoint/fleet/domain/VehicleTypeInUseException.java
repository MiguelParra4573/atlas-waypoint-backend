package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class VehicleTypeInUseException extends ConflictException {

    public VehicleTypeInUseException(String code) {
        super(
                "El tipo "
                        + code
                        + " tiene vehículos sin dar de baja. Dalos de baja antes de retirar el"
                        + " tipo.");
    }
}
