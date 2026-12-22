package com.promethea.atlas.waypoint.common.outbox;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * {@link OutboxStore} con {@link DatabaseClient}, que se une a la transacción abierta en el
 * contexto de Reactor. El payload entra con {@code CAST(... AS jsonb)} y sale con {@code ::text}:
 * así no hace falta un codec propio.
 */
@Component
public class OutboxStoreR2dbc implements OutboxStore {

    private final DatabaseClient client;

    public OutboxStoreR2dbc(DatabaseClient client) {
        this.client = client;
    }

    @Override
    public Mono<Void> registrar(OutboxMensaje mensaje) {
        return client.sql(
                        """
                        INSERT INTO outbox
                            (id, aggregate_type, aggregate_id, event_type, message_key, payload)
                        VALUES
                            (:id, :tipo, :agregado, :evento, :clave, CAST(:payload AS jsonb))
                        """)
                .bind("id", mensaje.id())
                .bind("tipo", mensaje.aggregateType())
                .bind("agregado", mensaje.aggregateId())
                .bind("evento", mensaje.eventType())
                .bind("clave", mensaje.messageKey())
                .bind("payload", mensaje.payload())
                .then();
    }

    @Override
    public Flux<OutboxMensaje> pendientes(int limite) {
        return client.sql(
                        """
                        SELECT id, aggregate_type, aggregate_id, event_type, message_key,
                               payload::text AS payload
                        FROM outbox
                        WHERE published_at IS NULL
                        ORDER BY created_at, id
                        LIMIT :limite
                        FOR UPDATE SKIP LOCKED
                        """)
                .bind("limite", limite)
                .map(
                        (fila, meta) ->
                                new OutboxMensaje(
                                        Objects.requireNonNull(fila.get("id", UUID.class)),
                                        Objects.requireNonNull(
                                                fila.get("aggregate_type", String.class)),
                                        Objects.requireNonNull(
                                                fila.get("aggregate_id", UUID.class)),
                                        Objects.requireNonNull(
                                                fila.get("event_type", String.class)),
                                        Objects.requireNonNull(
                                                fila.get("message_key", String.class)),
                                        Objects.requireNonNull(fila.get("payload", String.class))))
                .all();
    }

    @Override
    public Mono<Void> marcarPublicada(UUID id, OffsetDateTime momento) {
        return client.sql(
                        "UPDATE outbox SET published_at = :momento, last_error = NULL"
                                + " WHERE id = :id")
                .bind("momento", momento)
                .bind("id", id)
                .then();
    }

    @Override
    public Mono<Void> registrarError(UUID id, String error) {
        return client.sql("UPDATE outbox SET last_error = :error WHERE id = :id")
                .bind("error", error)
                .bind("id", id)
                .then();
    }

    @Override
    public Mono<Long> contarPendientes() {
        return client.sql("SELECT COUNT(*) AS total FROM outbox WHERE published_at IS NULL")
                .map((fila, meta) -> Objects.requireNonNull(fila.get("total", Long.class)))
                .one();
    }

    @Override
    public Mono<Long> purgarPublicadasAntesDe(OffsetDateTime limite) {
        return client.sql("DELETE FROM outbox WHERE published_at < :limite")
                .bind("limite", limite)
                .fetch()
                .rowsUpdated();
    }
}
