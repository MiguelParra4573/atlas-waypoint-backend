package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El vehículo elegido no puede hacer la jornada. Sale como 422 con "field":"vehicleId". */
public class InvalidWorkdayVehicleException extends BusinessRuleException {

    public InvalidWorkdayVehicleException(String motivo) {
        super(motivo);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("vehicleId");
    }
}
