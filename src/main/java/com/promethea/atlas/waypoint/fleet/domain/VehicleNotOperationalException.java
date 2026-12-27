package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.UUID;

public class VehicleNotOperationalException extends BusinessRuleException {
    public VehicleNotOperationalException(
            UUID vehicleId, String placa, VehicleStatus vehicleStatus) {
        super(
                "El vehículo "
                        + placa
                        + " no puede recibir conductor porque está en «"
                        + NombresDeVehiculo.de(vehicleStatus)
                        + "».",
                vehicleId);
    }
}
