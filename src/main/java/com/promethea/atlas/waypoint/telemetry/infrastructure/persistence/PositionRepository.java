package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.domain.Position;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface PositionRepository extends ReactiveCrudRepository<Position, Long> {

    /**
     * Idempotencia de la ingesta. El descarte definitivo lo garantiza el índice único {@code
     * (vehicle_id, ts)}; esta consulta solo evita el viaje a la base en el caso frecuente.
     */
    Mono<Boolean> existsByVehicleIdAndTs(UUID vehicleId, OffsetDateTime ts);

    /**
     * Recorrido de un vehículo en un rango. Usa el índice único {@code (vehicle_id, ts)}, que es la
     * razón de que exista.
     */
    @Query(
            """
            SELECT * FROM position
            WHERE vehicle_id = :vehicleId AND ts >= :desde AND ts < :hasta
            ORDER BY ts
            LIMIT :limite
            """)
    Flux<Position> findRecorrido(
            UUID vehicleId, OffsetDateTime desde, OffsetDateTime hasta, int limite);

    /** Página por cursor: evita el OFFSET, que se degrada cuando la tabla crece (H12). */
    @Query(
            """
            SELECT * FROM position
            WHERE vehicle_id = :vehicleId AND (ts, id) > (:ultimoTs, :ultimoId)
            ORDER BY ts, id
            LIMIT :size
            """)
    Flux<Position> findDespuesDe(UUID vehicleId, OffsetDateTime ultimoTs, long ultimoId, int size);

    Mono<Position> findFirstByVehicleIdOrderByTsDesc(UUID vehicleId);

    /**
     * Última posición de cada vehículo que no está de baja. Es la consulta que reconstruye Redis
     * cuando se reinicia y el snapshot queda vacío (H09).
     */
    @Query(
            """
            SELECT DISTINCT ON (p.vehicle_id) p.*
            FROM position p
            JOIN vehicle v ON v.id = p.vehicle_id
            WHERE v.status <> 'DECOMMISSIONED'
            ORDER BY p.vehicle_id, p.ts DESC
            """)
    Flux<Position> findUltimaPorVehiculo();
}
