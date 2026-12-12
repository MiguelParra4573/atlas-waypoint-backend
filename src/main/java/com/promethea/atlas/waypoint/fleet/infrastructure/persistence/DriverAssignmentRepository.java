package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface DriverAssignmentRepository extends ReactiveCrudRepository<DriverAssignment, UUID> {

    Mono<DriverAssignment> findByVehicleIdAndEndedAtIsNull(UUID vehicleId);

    Mono<DriverAssignment> findByDriverIdAndEndedAtIsNull(UUID driverId);

    Flux<DriverAssignment> findByVehicleIdOrderByStartedAtDesc(UUID vehicleId);

    /**
     * Quién conducía el vehículo en un instante dado. Es lo que permite atribuir una alerta
     * histórica a un conductor. Si hubiera periodos cerrados solapados, que el esquema no impide,
     * gana el más reciente.
     */
    @Query(
            """
            SELECT * FROM driver_assignment
            WHERE vehicle_id = :vehicleId
              AND started_at <= :momento
              AND (ended_at IS NULL OR ended_at > :momento)
            ORDER BY started_at DESC
            LIMIT 1
            """)
    Mono<DriverAssignment> findVigenteEn(UUID vehicleId, OffsetDateTime momento);
}
