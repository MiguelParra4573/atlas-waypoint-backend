package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface DriverStore {

    Mono<Driver> guardar(Driver conductor);

    Mono<Driver> buscarPorId(UUID id);

    Mono<Boolean> existeDocumento(String document);

    Flux<Driver> listar(PageParams pagina);

    Mono<Long> contar();
}
