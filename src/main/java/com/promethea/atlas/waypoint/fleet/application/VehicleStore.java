package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface VehicleStore {

    Mono<Vehicle> guardar(Vehicle vehiculo);

    Mono<Vehicle> buscarPorId(UUID id);

    Mono<Boolean> existePlaca(String plate);

    Flux<Vehicle> listarOperativos(PageParams pagina);

    Mono<Long> contarOperativos();

    /**
     * Cambia el estado solo si en la base sigue en {@code esperado}: un UPDATE condicional.
     * Devuelve {@code false}, sin escribir, si ya estaba en otro.
     */
    Mono<Boolean> cambiarEstadoSi(UUID id, VehicleStatus esperado, VehicleStatus nuevo);
}
