package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.fleet.application.VehicleAvailability;
import com.promethea.atlas.waypoint.fleet.application.VehiculoConConductor;
import com.promethea.atlas.waypoint.fleet.application.VehiculoElegible;
import java.util.Collection;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface FleetVehicles {

    Mono<VehicleAvailability> buscar(UUID vehicleId);

    /** Los vehículos operativos entre los que se elige al asignar, por placa. */
    Flux<VehiculoElegible> elegibles();

    /** Esos vehículos, dados de baja o no, con quien los conduce ahora. */
    Flux<VehiculoConConductor> conConductor(Collection<UUID> vehicleIds);
}
