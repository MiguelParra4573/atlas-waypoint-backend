package com.promethea.atlas.waypoint.delivery.infrastructure.fleet;

import com.promethea.atlas.waypoint.delivery.application.EstadoDelVehiculo;
import com.promethea.atlas.waypoint.fleet.application.VehicleService;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class EstadoDelVehiculoAdapter implements EstadoDelVehiculo {

    private final VehicleService flota;

    public EstadoDelVehiculoAdapter(VehicleService flota) {
        this.flota = flota;
    }

    @Override
    public Mono<Boolean> activarSiLibre(UUID vehicleId) {
        return flota.activarSiLibre(vehicleId);
    }

    @Override
    public Mono<Boolean> liberarSiActivo(UUID vehicleId) {
        return flota.liberarSiActivo(vehicleId);
    }
}
