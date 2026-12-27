package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;

public class InvalidVehicleTransitionException extends BusinessRuleException {

    public InvalidVehicleTransitionException(VehicleStatus origen, VehicleStatus destino) {
        super(
                "El vehículo no puede pasar de «"
                        + NombresDeVehiculo.de(origen)
                        + "» a «"
                        + NombresDeVehiculo.de(destino)
                        + "».");
    }
}
