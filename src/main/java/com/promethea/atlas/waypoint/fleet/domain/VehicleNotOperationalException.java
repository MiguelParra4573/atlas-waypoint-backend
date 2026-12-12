package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.UUID;

public class VehicleNotOperationalException extends BusinessRuleException {
    public VehicleNotOperationalException(UUID vehicleId, VehicleStatus vehicleStatus) {
        super(
                "El vehículo "
                        + vehicleId
                        + " no puede recibir conductor porque está en estado "
                        + vehicleStatus);
    }
}
