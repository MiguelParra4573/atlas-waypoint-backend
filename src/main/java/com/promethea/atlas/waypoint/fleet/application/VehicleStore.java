package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface VehicleStore {

    Mono<Vehicle> guardar(Vehicle vehiculo);

    Mono<Vehicle> buscarPorId(UUID id);

    Mono<Boolean> existePlaca(String plate);

    Flux<Vehicle> listarOperativos(PageParams pagina);

    Mono<Long> contarOperativos();
}
