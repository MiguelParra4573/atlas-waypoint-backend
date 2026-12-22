/**
 * Adaptador de alert hacia el outbox transaccional (T01).
 *
 * <p><b>Va aqui:</b> la implementacion de {@code AlertChangeNotifier}, que arma el payload del
 * evento y lo registra en la tabla {@code outbox}; la publicacion a Kafka la hace el rele de {@code
 * common.outbox}, no este paquete.
 *
 * <p><b>No va aqui:</b> reglas de negocio ni llamadas a Kafka: el registro debe sumarse a la
 * transaccion del caso de uso, y publicar directo es lo que T01 reemplaza.
 *
 * <p>Fase 6: T01.
 */
package com.promethea.atlas.waypoint.alert.infrastructure.outbox;
