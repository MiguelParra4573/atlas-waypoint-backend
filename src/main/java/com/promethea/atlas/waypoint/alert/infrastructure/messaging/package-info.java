/**
 * Configuracion de mensajeria de alert.
 *
 * <p><b>Va aqui:</b> el registro de las propiedades {@code waypoint.alertas.*}.
 *
 * <p><b>No va aqui:</b> el envio a Kafka. Desde T01 las alertas no se publican directo: el
 * adaptador de {@code infrastructure.outbox} escribe la fila de {@code outbox} en la transaccion
 * del caso de uso y el rele de {@code common.outbox} publica a {@code alerts.events} con clave
 * {@code vehicleId}.
 *
 * <p>Fase 6: alertas y KPIs (P14).
 */
package com.promethea.atlas.waypoint.alert.infrastructure.messaging;
