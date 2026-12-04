package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class VehicleNotFoundException extends NotFoundException {
    public VehicleNotFoundException(UUID id) {
        super("No existe un vehículo con el id " + id);
    }
}
