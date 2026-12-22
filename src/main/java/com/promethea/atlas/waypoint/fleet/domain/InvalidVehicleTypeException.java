package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El tipo del vehículo no existe en el catálogo o está dado de baja. */
public class InvalidVehicleTypeException extends BusinessRuleException {

    public InvalidVehicleTypeException(String code) {
        super("El tipo de vehículo " + code + " no existe o está dado de baja");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("type");
    }
}
