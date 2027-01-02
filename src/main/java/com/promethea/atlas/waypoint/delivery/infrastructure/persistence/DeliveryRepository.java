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

    /** Todas las del vehículo, también los paquetes de sus jornadas. */
    Flux<Delivery> findByVehicleId(UUID vehicleId);

    /** Las entregas sueltas del vehículo, sin los paquetes de sus jornadas. */
    Flux<Delivery> findByVehicleIdAndPackageCodeIsNull(UUID vehicleId);

    Flux<Delivery> findByStatus(DeliveryStatus status);

    /** Si alguna entrega o jornada usa el punto: entonces no se puede borrar. */
    @Query(
            """
            SELECT EXISTS (SELECT 1 FROM delivery
                           WHERE origin_location_id = :locationId
                              OR destination_location_id = :locationId)
                OR EXISTS (SELECT 1 FROM workday_stop WHERE location_id = :locationId)
                OR EXISTS (SELECT 1 FROM workday WHERE origin_location_id = :locationId)
            """)
    Mono<Boolean> existsByLocationId(UUID locationId);

    /**
     * Las entregas sueltas abiertas de un vehículo, de la más antigua a la más nueva: un vehículo
     * puede tener varias a la vez (G-WPT-032).
     */
    @Query(
            """
            SELECT * FROM delivery
            WHERE vehicle_id = :vehicleId
              AND package_code IS NULL
              AND status IN ('PENDING', 'IN_TRANSIT', 'DELAYED')
            ORDER BY planned_start
            """)
    Flux<Delivery> findActivasPorVehiculo(UUID vehicleId);

    /** Si el vehículo lleva algo en curso, sea una entrega suelta o un paquete. */
    @Query(
            """
            SELECT EXISTS (SELECT 1 FROM delivery
                           WHERE vehicle_id = :vehicleId
                             AND status IN ('IN_TRANSIT', 'DELAYED'))
            """)
    Mono<Boolean> existeEnCurso(UUID vehicleId);

    /** Cuántas entregas hay en la bandeja de pendientes: el total de su página. */
    @Query("SELECT count(*) FROM delivery WHERE vehicle_id IS NULL AND package_code IS NULL")
    Mono<Long> contarSinAsignar();

    /** Entregas sueltas cuya ventana ya venció sin entregar: disparan DELIVERY_DELAYED. */
    @Query(
            """
            SELECT * FROM delivery
            WHERE planned_end < :momento
              AND package_code IS NULL
              AND status IN ('PENDING', 'IN_TRANSIT')
            """)
    Flux<Delivery> findVencidasSinEntregar(OffsetDateTime momento);

    /**
     * Escribe el estado, su motivo y las horas reales solo si la fila sigue en uno de {@code
     * previos}; devuelve las filas afectadas (0 si otra transición se adelantó).
     */
    @Modifying
    @Query(
            """
            UPDATE delivery
            SET status = :estado,
                failure_reason = :motivo,
                actual_departure_at = :salida,
                actual_arrival_at = :llegada,
                updated_at = now()
            WHERE id = :id AND status IN (:previos)
            """)
    Mono<Integer> actualizarEstadoSiEstaba(
            UUID id,
            String estado,
            @Nullable String motivo,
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

    /** Entregas sueltas sin vehículo: la bandeja de pendientes del despachador. */
    @Query(
            """
            SELECT * FROM delivery
            WHERE vehicle_id IS NULL AND package_code IS NULL
            ORDER BY planned_start, id LIMIT :size OFFSET :offset
            """)
    Flux<Delivery> findSinAsignar(int size, long offset);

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
