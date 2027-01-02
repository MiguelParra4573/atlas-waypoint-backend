package com.promethea.atlas.waypoint.delivery.infrastructure.fleet;

import com.promethea.atlas.waypoint.delivery.application.FleetVehicles;
import com.promethea.atlas.waypoint.fleet.application.VehicleAvailability;
import com.promethea.atlas.waypoint.fleet.application.VehicleService;
import com.promethea.atlas.waypoint.fleet.application.VehiculoConConductor;
import com.promethea.atlas.waypoint.fleet.application.VehiculoElegible;
import java.util.Collection;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class FleetVehiclesAdapter implements FleetVehicles {

    private final VehicleService flota;

    public FleetVehiclesAdapter(VehicleService flota) {
        this.flota = flota;
    }

    @Override
    public Mono<VehicleAvailability> buscar(UUID vehicleId) {
        return flota.disponibilidad(vehicleId);
    }

    @Override
    public Flux<VehiculoElegible> elegibles() {
        return flota.elegibles();
    }

    @Override
    public Flux<VehiculoConConductor> conConductor(Collection<UUID> vehicleIds) {
        return flota.conConductor(vehicleIds);
    }
}
