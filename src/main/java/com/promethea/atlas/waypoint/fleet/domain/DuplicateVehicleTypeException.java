package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class DuplicateVehicleTypeException extends ConflictException {

    public DuplicateVehicleTypeException(String valor) {
        super("Ya existe un tipo de vehículo con ese código o nombre: " + valor);
    }
}
