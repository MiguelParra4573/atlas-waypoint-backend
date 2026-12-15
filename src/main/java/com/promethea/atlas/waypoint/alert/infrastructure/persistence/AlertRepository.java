package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface AlertRepository extends ReactiveCrudRepository<Alert, UUID> {

    /** La alerta abierta de ese vehículo y tipo, si existe. Es la base de la deduplicación. */
    @Query(
            """
            SELECT * FROM alert
            WHERE vehicle_id = :vehicleId AND type = :type AND status <> 'RESOLVED'
            """)
    Mono<Alert> findAbierta(UUID vehicleId, AlertType type);

    @Query(
            "SELECT * FROM alert WHERE status <> 'RESOLVED' ORDER BY triggered_at DESC LIMIT :size"
                    + " OFFSET :offset")
    Flux<Alert> findAbiertas(int size, long offset);

    Flux<Alert> findByVehicleIdOrderByTriggeredAtDesc(UUID vehicleId);

    /** Alertas por minuto, una de las señales del dashboard de operación. */
    @Query("SELECT count(*) FROM alert WHERE triggered_at >= :desde")
    Mono<Long> contarDesde(OffsetDateTime desde);

    /*
    ESQUELETO · dos consultas de P15
    Terminaste AlertStoreAdapterTests pasa. Al terminar, borra este comentario.

    1 · reconocerSiActiva
    Firma     @Modifying @Query(...) Mono<Integer> reconocerSiActiva(UUID id, UUID usuario,
                  OffsetDateTime momento)
    Hace      UPDATE alert SET status = 'ACKNOWLEDGED', acknowledged_by = :usuario,
              acknowledged_at = :momento WHERE id = :id AND status = 'ACTIVE'
    Devuelve  Las filas cambiadas: 1 si reconoció, 0 si no estaba ACTIVE o no existe.
    Por qué   El WHERE status = 'ACTIVE' hace que de dos operadores a la vez solo uno gane, y que
              el primer acknowledged_by no se pise (camino de error 8, criterio 5).
    Ojo       Un UPDATE directo no pasa por @LastModifiedDate: last_seen_at no cambia al
              reconocer. Queda como lo dejó P14 (V-WPT-10).
    Igual a   RefreshTokenRepository.marcarUsado, en security.

    2 · contarAbiertas
    Firma     @Query("SELECT count(*) FROM alert WHERE status <> 'RESOLVED'") Mono<Long>
              contarAbiertas()
    */
}
