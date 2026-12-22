/**
 * Outbox transaccional (T01, G-WPT-046): el evento de negocio se guarda en la tabla {@code outbox}
 * en la misma transacción que el cambio, y un relé reactivo lo publica a Kafka después. Garantiza
 * entrega al menos una vez: un fallo entre el envío y la marca de publicado republica, y el
 * consumidor deduplica por la cabecera {@code eventId}.
 *
 * <p>Como el resto de {@code common}, no conoce a ningún módulo de negocio: cada módulo arma su
 * payload y lo registra con {@link com.promethea.atlas.waypoint.common.outbox.OutboxStore}.
 *
 * <p>Fase 6: T01.
 */
package com.promethea.atlas.waypoint.common.outbox;
