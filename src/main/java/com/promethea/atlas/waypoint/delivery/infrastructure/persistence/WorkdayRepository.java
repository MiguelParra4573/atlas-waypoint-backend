package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
interface WorkdayRepository extends ReactiveCrudRepository<WorkdayRow, UUID> {

    /** Una fila por parada; una jornada sin paradas da una sola, sin coordenadas. */
    record ParadaVigente(
            UUID id,
            UUID vehicleId,
            LocalDate workDate,
            UUID centerId,
            String centerName,
            WorkdayStatus status,
            @Nullable BigDecimal lat,
            @Nullable BigDecimal lon,
            long cargoKg) {}

    @Query(
            """
            SELECT w.id, w.vehicle_id, w.work_date, w.center_id, c.name AS center_name, w.status,
                   l.lat, l.lon, COALESCE(SUM(d.cargo_kg), 0) AS cargo_kg
            FROM workday w
            JOIN distribution_center c ON c.id = w.center_id
            LEFT JOIN workday_stop s ON s.workday_id = w.id
            LEFT JOIN location l ON l.id = s.location_id
            LEFT JOIN delivery d ON d.workday_id = w.id AND d.workday_stop_id = s.id
            WHERE w.status <> 'CANCELLED'
              AND w.vehicle_id IN (:vehiculos) AND w.work_date IN (:fechas)
            GROUP BY w.id, c.id, s.id, l.id
            """)
    Flux<ParadaVigente> vigentes(Collection<UUID> vehiculos, Collection<LocalDate> fechas);

    /**
     * Devuelve las filas afectadas: 0 si la jornada ya no está en {@code previo} y {@code version}.
     */
    @Modifying
    @Query(
            """
            UPDATE workday
            SET status = :estado,
                departed_at = :salida,
                departure_estimated = :estimada,
                closed_at = :cierre,
                version = version + 1,
                updated_at = now()
            WHERE id = :id AND status = :previo AND version = :version
            """)
    Mono<Integer> actualizarEstadoSiEstaba(
            UUID id,
            String previo,
            int version,
            String estado,
            @Nullable OffsetDateTime salida,
            boolean estimada,
            @Nullable OffsetDateTime cierre);
}
