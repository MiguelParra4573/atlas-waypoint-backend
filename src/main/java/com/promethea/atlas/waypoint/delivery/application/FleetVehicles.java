package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.fleet.application.VehicleAvailability;
import java.util.UUID;
import reactor.core.publisher.Mono;

public interface FleetVehicles {

    Mono<VehicleAvailability> buscar(UUID vehicleId);
}
