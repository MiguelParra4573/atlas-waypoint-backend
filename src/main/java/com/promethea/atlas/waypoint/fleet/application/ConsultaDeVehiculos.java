package com.promethea.atlas.waypoint.fleet.application;

import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Lo que otros módulos preguntan sobre los vehículos. Lo usa el adaptador de alert. */
@Service
public class ConsultaDeVehiculos {

    private final VehicleStore vehiculos;

    public ConsultaDeVehiculos(VehicleStore vehiculos) {
        this.vehiculos = vehiculos;
    }

    /** El vehículo, dado de baja o no; vacío si no existe. */
    public Mono<VehiculoDeFlota> porId(UUID id) {
        return vehiculos.buscarPorId(id).map(VehiculoDeFlota::de);
    }

    /** Toda la flota operativa (sin dados de baja), por placa. */
    public Flux<VehiculoDeFlota> operativos() {
        return vehiculos.listarOperativos().map(VehiculoDeFlota::de);
    }
}
