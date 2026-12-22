package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;

public class VehicleTypeNotFoundException extends NotFoundException {

    public VehicleTypeNotFoundException(String code) {
        super("No existe un tipo de vehículo con el código " + code);
    }
}
