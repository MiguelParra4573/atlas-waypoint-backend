package com.promethea.atlas.waypoint.common.outbox;

import java.time.OffsetDateTime;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Puerto de la tabla {@code outbox}. {@link #registrar} se llama dentro de la transacción del
 * cambio de negocio y se une a ella; {@link #pendientes} solo tiene sentido dentro de la
 * transacción del relé, que mantiene los bloqueos hasta marcar las filas.
 */
public interface OutboxStore {

    /**
     * Inserta la fila; falla si la inserción falla, para que la transacción del cambio revierta.
     */
    Mono<Void> registrar(OutboxMensaje mensaje);

    /**
     * Hasta {@code limite} filas sin publicar, por {@code created_at, id}, bloqueadas con {@code
     * FOR UPDATE SKIP LOCKED}: dos relés no toman la misma fila.
     */
    Flux<OutboxMensaje> pendientes(int limite);

    Mono<Void> marcarPublicada(UUID id, OffsetDateTime momento);

    /** Anota el último fallo; la fila sigue pendiente. */
    Mono<Void> registrarError(UUID id, String error);

    /** Cuántas filas siguen sin publicar. */
    Mono<Long> contarPendientes();

    /** Borra las publicadas antes de {@code limite}; devuelve cuántas. */
    Mono<Long> purgarPublicadasAntesDe(OffsetDateTime limite);
}
