package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.reactive.ReactiveSortingRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface VehicleRepository
        extends ReactiveCrudRepository<VehicleRow, UUID>,
                ReactiveSortingRepository<VehicleRow, UUID> {

    Mono<VehicleRow> findByPlate(String plate);

    Mono<Boolean> existsByPlate(String plate);

    Flux<VehicleRow> findByStatus(VehicleStatus status);

    /** Flota operativa: lo que cuenta como denominador del KPI de utilización. */
    @Query(
            "SELECT * FROM vehicle WHERE status <> 'DECOMMISSIONED' ORDER BY plate LIMIT :size"
                    + " OFFSET :offset")
    Flux<VehicleRow> findOperativos(int size, long offset);

    /** UPDATE condicional: escribe solo si el vehículo sigue en {@code esperado}. */
    @Modifying
    @Query(
            "UPDATE vehicle SET status = :nuevo, updated_at = now() WHERE id = :id AND status ="
                    + " :esperado")
    Mono<Integer> actualizarEstadoSiEstaba(UUID id, String esperado, String nuevo);

    @Query("SELECT count(*) FROM vehicle WHERE status <> 'DECOMMISSIONED'")
    Mono<Long> countOperativos();
}
