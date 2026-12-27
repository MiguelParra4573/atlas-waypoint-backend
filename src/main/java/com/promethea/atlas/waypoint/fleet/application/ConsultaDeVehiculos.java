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

    /**
     * {@code true} si no está dado de baja; dentro de una transacción, además impide que se dé de
     * baja hasta que termine.
     */
    public Mono<Boolean> bloquearOperativo(UUID id) {
        return vehiculos.bloquearOperativo(id);
    }

    /** Toda la flota operativa (sin dados de baja), por placa. */
    public Flux<VehiculoDeFlota> operativos() {
        return vehiculos.listarOperativos().map(VehiculoDeFlota::de);
    }
}
