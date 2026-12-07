package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface LocationStore {

    Mono<Location> guardar(Location punto);

    Mono<Location> buscarPorId(UUID id);

    Flux<Location> listar(PageParams pagina);

    Mono<Long> contar();

    Mono<Boolean> estaReferenciado(UUID id);

    Mono<Void> borrar(UUID id);
}
