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

    /** Una jornada de la lista, con las columnas sueltas. */
    record FilaDeLista(
            UUID id,
            int version,
            LocalDate workDate,
            UUID vehicleId,
            UUID centerId,
            String centerName,
            WorkdayStatus status,
            OffsetDateTime departureAt,
            OffsetDateTime returnLimitAt,
            int serviceMinutes,
            int breakMinutes,
            @Nullable Integer distanceM,
            @Nullable OffsetDateTime plannedReturnAt,
            int stopCount,
            int packageCount,
            int totalKg) {}

    @Query(
            """
            SELECT w.id, w.version, w.work_date, w.vehicle_id, w.center_id, c.name AS center_name,
                   w.status, w.departure_at, w.return_limit_at, w.service_minutes, w.break_minutes,
                   w.distance_m, w.planned_return_at, p.package_count, p.total_kg,
                   (SELECT count(*) FROM workday_stop s WHERE s.workday_id = w.id) AS stop_count
            FROM workday w
            JOIN distribution_center c ON c.id = w.center_id
            CROSS JOIN LATERAL (
              SELECT count(*) AS package_count, COALESCE(SUM(d.cargo_kg), 0) AS total_kg
              FROM delivery d WHERE d.workday_id = w.id) p
            WHERE w.work_date BETWEEN :desde AND :hasta
              AND (CAST(:vehiculo AS uuid) IS NULL OR w.vehicle_id = CAST(:vehiculo AS uuid))
              AND (CAST(:estado AS varchar) IS NULL OR w.status = CAST(:estado AS varchar))
            """)
    Flux<FilaDeLista> listar(
            LocalDate desde, LocalDate hasta, @Nullable UUID vehiculo, @Nullable String estado);

    /** Devuelve las filas afectadas: 0 si no es un borrador o ya no está en {@code version}. */
    @Modifying
    @Query(
            """
            UPDATE workday
            SET return_polyline = :regreso,
                distance_m = :metros,
                duration_s = :segundos,
                planned_return_at = :vuelta,
                version = version + 1,
                updated_at = now()
            WHERE id = :id AND status = 'DRAFT' AND version = :version
            """)
    Mono<Integer> actualizarTrazoSiEstaba(
            UUID id,
            int version,
            @Nullable String regreso,
            @Nullable Integer metros,
            @Nullable Integer segundos,
            @Nullable OffsetDateTime vuelta);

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

    /**
     * Devuelve las filas afectadas: 0 si la jornada ya no está en {@code estado} y {@code version}.
     */
    @Modifying
    @Query(
            """
            UPDATE workday
            SET vehicle_id = :vehiculo, version = version + 1, updated_at = now()
            WHERE id = :id AND status = :estado AND version = :version
            """)
    Mono<Integer> actualizarVehiculoSiEstaba(UUID id, String estado, int version, UUID vehiculo);
}
