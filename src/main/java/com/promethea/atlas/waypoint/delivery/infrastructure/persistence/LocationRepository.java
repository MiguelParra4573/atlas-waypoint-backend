package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.Location;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface LocationRepository extends ReactiveCrudRepository<Location, UUID> {

    /** Solo los activos: un punto desactivado no se ofrece como origen ni destino (G-WPT-028). */
    @Query("SELECT * FROM location WHERE active ORDER BY name LIMIT :size OFFSET :offset")
    Flux<Location> findPagina(int size, long offset);

    @Query("SELECT count(*) FROM location WHERE active")
    Mono<Long> countActivos();
}
