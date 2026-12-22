package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class VehicleTypeInUseException extends ConflictException {

    public VehicleTypeInUseException(String code) {
        super("El tipo " + code + " tiene vehículos sin retirar: no se puede dar de baja");
    }
}
