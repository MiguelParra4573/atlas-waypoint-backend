package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface AlertRepository extends ReactiveCrudRepository<Alert, UUID> {

    /**
     * La alerta abierta sin regla de ese vehículo y tipo, si existe. Es la base de la
     * deduplicación; las de una regla propia no entran aquí.
     */
    @Query(
            """
            SELECT * FROM alert
            WHERE vehicle_id = :vehicleId AND type = :type AND rule_id IS NULL
                AND status <> 'RESOLVED'
            """)
    Mono<Alert> findAbierta(UUID vehicleId, AlertType type);

    /** Las no resueltas de reglas propias de zona u horario de un vehículo. */
    @Query(
            """
            SELECT * FROM alert
            WHERE vehicle_id = :vehicleId AND rule_id IS NOT NULL AND status <> 'RESOLVED'
            """)
    Flux<Alert> findAbiertasDeRegla(UUID vehicleId);

    /** Solo toca {@code last_seen_at}: un save completo podría reabrir una recién resuelta. */
    @Modifying
    @Query("UPDATE alert SET last_seen_at = :momento WHERE id = :id AND status <> 'RESOLVED'")
    Mono<Integer> refrescar(UUID id, OffsetDateTime momento);

    /**
     * En un solo UPDATE: la medida solo sube, y solo frente al mismo límite; una alerta sin medida
     * sigue sin ella.
     */
    @Modifying
    @Query(
            """
            UPDATE alert SET last_seen_at = :momento,
                measured_value = CASE
                    WHEN measured_value < :medida AND threshold_value = :limite THEN :medida
                    ELSE measured_value END
            WHERE id = :id AND status <> 'RESOLVED'
            """)
    Mono<Integer> refrescarSubiendoMedida(
            UUID id, OffsetDateTime momento, double medida, double limite);

    /**
     * Toca solo el estado y las fechas: un reconocimiento simultáneo se conserva. Bloquea en orden
     * de id, igual que {@link #reconocerActivas}, para que no se esperen mutuamente (deadlock).
     */
    @Query(
            """
            WITH elegidas AS (
                SELECT id FROM alert WHERE vehicle_id = :vehicleId AND status <> 'RESOLVED'
                ORDER BY id FOR UPDATE
            )
            UPDATE alert SET status = 'RESOLVED', resolved_at = :momento, last_seen_at = :momento
            FROM elegidas
            WHERE alert.id = elegidas.id
            RETURNING alert.*
            """)
    Flux<Alert> resolverDeVehiculo(UUID vehicleId, OffsetDateTime momento);

    /** Como {@link #resolverDeVehiculo}, para una sola alerta. */
    @Query(
            """
            UPDATE alert SET status = 'RESOLVED', resolved_at = :momento, last_seen_at = :momento
            WHERE id = :id AND status <> 'RESOLVED'
            RETURNING *
            """)
    Mono<Alert> resolverSiAbierta(UUID id, OffsetDateTime momento);

    @Query(
            "SELECT * FROM alert WHERE status <> 'RESOLVED' ORDER BY triggered_at DESC LIMIT :size"
                    + " OFFSET :offset")
    Flux<Alert> findAbiertas(int size, long offset);

    Flux<Alert> findByVehicleIdOrderByTriggeredAtDesc(UUID vehicleId);

    /** Alertas por minuto, una de las señales del dashboard de operación. */
    @Query("SELECT count(*) FROM alert WHERE triggered_at >= :desde")
    Mono<Long> contarDesde(OffsetDateTime desde);

    /**
     * Reconoce solo si sigue {@code ACTIVE}: de dos operadores a la vez gana uno y el primer {@code
     * acknowledged_by} no se pisa. Devuelve las filas cambiadas. El UPDATE directo no refresca
     * {@code last_seen_at} (V-WPT-10).
     */
    @Modifying
    @Query(
            """
            UPDATE alert SET status = 'ACKNOWLEDGED', acknowledged_by = :usuario,
                acknowledged_at = :momento
            WHERE id = :id AND status = 'ACTIVE'
            """)
    Mono<Integer> reconocerSiActiva(UUID id, UUID usuario, OffsetDateTime momento);

    /**
     * Como {@link #reconocerSiActiva}, para varias. Se bloquean en orden de id para que dos lotes
     * que se solapan no se esperen mutuamente (deadlock).
     */
    @Query(
            """
            WITH elegidas AS (
                SELECT id FROM alert WHERE id IN (:ids) AND status = 'ACTIVE'
                ORDER BY id FOR UPDATE
            )
            UPDATE alert SET status = 'ACKNOWLEDGED', acknowledged_by = :usuario,
                acknowledged_at = :momento
            FROM elegidas
            WHERE alert.id = elegidas.id
            RETURNING alert.*
            """)
    Flux<Alert> reconocerActivas(Collection<UUID> ids, UUID usuario, OffsetDateTime momento);

    @Query("SELECT count(*) FROM alert WHERE status <> 'RESOLVED'")
    Mono<Long> contarAbiertas();

    /** Las alertas no resueltas de un tipo: las revisa el barrido de pico y placa (P22). */
    @Query("SELECT * FROM alert WHERE type = :type AND status <> 'RESOLVED'")
    Flux<Alert> findAbiertasDeTipo(AlertType type);

    /** Las alertas no resueltas de una entrega: las cierra P13 al entregar (G-WPT-037). */
    @Query("SELECT * FROM alert WHERE delivery_id = :deliveryId AND status <> 'RESOLVED'")
    Flux<Alert> findAbiertasDeEntrega(UUID deliveryId);
}
