package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;

public class InvalidVehicleTransitionException extends BusinessRuleException {

    public InvalidVehicleTransitionException(VehicleStatus origen, VehicleStatus destino) {
        super("Transición inválida de " + origen + " a " + destino);
    }
}
