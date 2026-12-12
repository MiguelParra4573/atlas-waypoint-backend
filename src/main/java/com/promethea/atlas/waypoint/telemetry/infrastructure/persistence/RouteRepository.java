package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.domain.Route;
import java.util.UUID;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface RouteRepository extends ReactiveCrudRepository<Route, UUID> {

    Mono<Route> findByName(String name);

    Flux<Route> findByActiveTrue();
}
