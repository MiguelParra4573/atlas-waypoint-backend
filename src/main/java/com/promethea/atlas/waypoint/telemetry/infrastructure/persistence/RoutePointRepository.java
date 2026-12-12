package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.domain.RoutePoint;
import java.util.UUID;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

@Repository
public interface RoutePointRepository extends ReactiveCrudRepository<RoutePoint, UUID> {

    /** Los vértices en el orden en que el simulador los recorre. */
    Flux<RoutePoint> findByRouteIdOrderBySeq(UUID routeId);
}
