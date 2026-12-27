package com.promethea.atlas.waypoint.alert.application;

import java.time.LocalDate;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Puerto de salida: los datos de los vehículos, que son de fleet. */
public interface DatosDeVehiculos {

    /** El vehículo con su exención evaluada en esa fecha; vacío si no existe. */
    Mono<VehiculoVigilado> vehiculo(UUID vehicleId, LocalDate fecha);

    /** La flota operativa, por placa, con la exención evaluada en esa fecha. */
    Flux<VehiculoVigilado> operativos(LocalDate fecha);
}
