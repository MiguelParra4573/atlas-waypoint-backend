package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.reactive.ReactiveSortingRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface VehicleRepository
        extends ReactiveCrudRepository<Vehicle, UUID>, ReactiveSortingRepository<Vehicle, UUID> {

    Mono<Vehicle> findByPlate(String plate);

    Mono<Boolean> existsByPlate(String plate);

    Flux<Vehicle> findByStatus(VehicleStatus status);

    /** Flota operativa: lo que cuenta como denominador del KPI de utilización. */
    @Query(
            "SELECT * FROM vehicle WHERE status <> 'DECOMMISSIONED' ORDER BY plate LIMIT :size"
                    + " OFFSET :offset")
    Flux<Vehicle> findOperativos(int size, long offset);

    @Query("SELECT count(*) FROM vehicle WHERE status <> 'DECOMMISSIONED'")
    Mono<Long> countOperativos();
}
