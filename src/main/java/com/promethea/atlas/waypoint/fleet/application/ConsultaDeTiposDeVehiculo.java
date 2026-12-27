package com.promethea.atlas.waypoint.fleet.application;

import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/** Lo que otros módulos preguntan sobre tipos de vehículo. Lo usa el adaptador de alert. */
@Service
public class ConsultaDeTiposDeVehiculo {

    private final VehicleTypeStore tipos;

    public ConsultaDeTiposDeVehiculo(VehicleTypeStore tipos) {
        this.tipos = tipos;
    }

    public Mono<Boolean> existe(String codigo) {
        return tipos.buscar(codigo).hasElement();
    }
}
