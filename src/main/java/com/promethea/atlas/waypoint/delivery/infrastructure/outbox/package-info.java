/**
 * Adaptador de delivery hacia el outbox transaccional (T01).
 *
 * <p><b>Va aqui:</b> la implementacion de {@code DeliveryChangeNotifier}, que arma el payload del
 * evento y lo registra en la tabla {@code outbox}; la publicacion a Kafka la hace el rele de {@code
 * common.outbox}.
 *
 * <p><b>No va aqui:</b> reglas de negocio ni llamadas a Kafka.
 *
 * <p>Fase 6: T01.
 */
package com.promethea.atlas.waypoint.delivery.infrastructure.outbox;
