/**
 * Adaptadores de Kafka de telemetry, con reactor-kafka.
 *
 * <p><b>Va aqui:</b> el consumer del topic {@code telemetry.raw}, con sus reintentos y el envio a
 * {@code telemetry.dlt} cuando se agotan.
 *
 * <p><b>No va aqui:</b> reglas de negocio: el consumer convierte el mensaje y llama al caso de uso
 * de {@code application}; el producer implementa un puerto de publicacion. La clave de cada mensaje
 * es el {@code vehicleId}, para conservar el orden por vehiculo.
 *
 * <p>Fase 3: Kafka e ingesta (P09).
 */
package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;
