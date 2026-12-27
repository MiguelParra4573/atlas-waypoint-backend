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

    /**
     * {@code true} si el vehículo no está dado de baja; entonces su fila queda bloqueada contra
     * cambios hasta que termine la transacción. Va a la base, no a la caché: solo para escribir.
     */
    Mono<Boolean> bloquearOperativo(UUID vehicleId);
}
