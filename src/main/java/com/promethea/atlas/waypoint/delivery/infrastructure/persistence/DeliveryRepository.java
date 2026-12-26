package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface DeliveryRepository extends ReactiveCrudRepository<Delivery, UUID> {

    Flux<Delivery> findByVehicleId(UUID vehicleId);

    Flux<Delivery> findByStatus(DeliveryStatus status);

    /** Si alguna entrega usa el punto como origen o destino: entonces no se puede borrar. */
    @Query(
            "SELECT EXISTS (SELECT 1 FROM delivery WHERE origin_location_id = :locationId OR"
                    + " destination_location_id = :locationId)")
    Mono<Boolean> existsByLocationId(UUID locationId);

    /**
     * Las entregas abiertas de un vehículo, de la más antigua a la más nueva: un vehículo puede
     * tener varias a la vez (G-WPT-032).
     */
    @Query(
            """
            SELECT * FROM delivery
            WHERE vehicle_id = :vehicleId
              AND status IN ('PENDING', 'IN_TRANSIT', 'DELAYED')
            ORDER BY planned_start
            """)
    Flux<Delivery> findActivasPorVehiculo(UUID vehicleId);

    /** Cuántas entregas hay en la bandeja de pendientes: el total de su página. */
    @Query("SELECT count(*) FROM delivery WHERE vehicle_id IS NULL")
    Mono<Long> contarSinAsignar();

    /** Entregas cuya ventana ya venció y siguen sin entregar: disparan DELIVERY_DELAYED. */
    @Query(
            """
            SELECT * FROM delivery
            WHERE planned_end < :momento
              AND status IN ('PENDING', 'IN_TRANSIT')
            """)
    Flux<Delivery> findVencidasSinEntregar(OffsetDateTime momento);

    /**
     * Escribe el estado y las horas reales solo si la fila sigue en uno de {@code previos};
     * devuelve las filas afectadas (0 si otra transición se adelantó).
     */
    @Modifying
    @Query(
            """
            UPDATE delivery
            SET status = :estado,
                actual_departure_at = :salida,
                actual_arrival_at = :llegada,
                updated_at = now()
            WHERE id = :id AND status IN (:previos)
            """)
    Mono<Integer> actualizarEstadoSiEstaba(
            UUID id,
            String estado,
            @Nullable OffsetDateTime salida,
            @Nullable OffsetDateTime llegada,
            List<String> previos);

    /** Escribe la llegada al origen una sola vez; devuelve las filas afectadas. */
    @Modifying
    @Query(
            """
            UPDATE delivery
            SET origin_arrived_at = :llegada,
                updated_at = now()
            WHERE id = :id
              AND status = 'PENDING'
              AND vehicle_id = :vehicleId
              AND origin_arrived_at IS NULL
            """)
    Mono<Integer> anotarLlegadaAlOrigen(UUID id, UUID vehicleId, OffsetDateTime llegada);

    /** Entregas sin vehículo: la bandeja de pendientes del despachador. */
    @Query(
            "SELECT * FROM delivery WHERE vehicle_id IS NULL ORDER BY planned_start LIMIT :size"
                    + " OFFSET :offset")
    Flux<Delivery> findSinAsignar(int size, long offset);

    @Query("SELECT * FROM delivery ORDER BY planned_start DESC LIMIT :size OFFSET :offset")
    Flux<Delivery> findPagina(int size, long offset);

    /** El listado general: la más reciente primero; {@code estado} nulo no filtra. */
    @Query(
            """
            SELECT * FROM delivery
            WHERE (CAST(:estado AS text) IS NULL OR status = CAST(:estado AS text))
            ORDER BY planned_start DESC, id LIMIT :size OFFSET :offset
            """)
    Flux<Delivery> findPaginaPorEstado(@Nullable String estado, int size, long offset);

    @Query(
            """
            SELECT count(*) FROM delivery
            WHERE (CAST(:estado AS text) IS NULL OR status = CAST(:estado AS text))
            """)
    Mono<Long> contarPorEstado(@Nullable String estado);

    /** Numerador y denominador del KPI de entregas a tiempo, en una sola consulta. */
    @Query(
            """
            SELECT count(*) FILTER (WHERE actual_arrival_at <= planned_end) AS a_tiempo,
                   count(*) AS cerradas
            FROM delivery
            WHERE status = 'DELIVERED' AND actual_arrival_at >= :desde
            """)
    Mono<CumplimientoEntregas> calcularCumplimiento(OffsetDateTime desde);

    /** Proyección del KPI; no es una tabla. */
    record CumplimientoEntregas(long aTiempo, long cerradas) {

        public double porcentaje() {
            return cerradas == 0 ? 0d : (double) aTiempo * 100 / cerradas;
        }
    }
}
