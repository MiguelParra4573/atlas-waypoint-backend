package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/** Lo que otros módulos preguntan sobre tipos de vehículo. Lo usa el adaptador de alert. */
@Service
public class ConsultaDeTiposDeVehiculo {

    private final VehicleStore vehiculos;
    private final VehicleTypeStore tipos;

    public ConsultaDeTiposDeVehiculo(VehicleStore vehiculos, VehicleTypeStore tipos) {
        this.vehiculos = vehiculos;
        this.tipos = tipos;
    }

    /** El código del tipo de ese vehículo; vacío si no existe. */
    public Mono<String> delVehiculo(UUID vehicleId) {
        return vehiculos.buscarPorId(vehicleId).map(Vehicle::type);
    }

    public Mono<Boolean> existe(String codigo) {
        return tipos.buscar(codigo).hasElement();
    }
}
