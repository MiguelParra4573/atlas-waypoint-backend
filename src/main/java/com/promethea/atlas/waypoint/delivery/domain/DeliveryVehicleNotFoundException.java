package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class DeliveryVehicleNotFoundException extends NotFoundException {

    public DeliveryVehicleNotFoundException(UUID vehicleId) {
        super("Este vehículo no existe o fue eliminado.", vehicleId);
    }
}
