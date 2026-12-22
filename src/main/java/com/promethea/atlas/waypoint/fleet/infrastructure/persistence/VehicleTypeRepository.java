package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.VehicleType;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface VehicleTypeRepository extends ReactiveCrudRepository<VehicleType, String> {

    @Query(
            """
            SELECT * FROM vehicle_type
            WHERE (CAST(:active AS boolean) IS NULL OR active = :active)
            ORDER BY name LIMIT :size OFFSET :offset
            """)
    Flux<VehicleType> findPagina(@Nullable Boolean active, int size, long offset);

    @Query(
            "SELECT count(*) FROM vehicle_type WHERE (CAST(:active AS boolean) IS NULL OR active ="
                    + " :active)")
    Mono<Long> contar(@Nullable Boolean active);
}
