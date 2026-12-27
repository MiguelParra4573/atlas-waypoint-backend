package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;
import java.util.UUID;

/** Un vehículo retirado no admite dispositivo GPS. */
public class VehicleDecommissionedException extends BusinessRuleException {

    public VehicleDecommissionedException(UUID vehicleId, String placa) {
        super("El vehículo " + placa + " está de baja y no admite un GPS.", vehicleId);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("vehicleId");
    }
}
