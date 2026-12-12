/**
 * Adaptadores de Kafka de alert, con reactor-kafka.
 *
 * <p><b>Va aqui:</b> el producer del topic {@code alerts.events}, que publica cada alerta nueva.
 *
 * <p><b>No va aqui:</b> reglas de negocio: el consumer convierte el mensaje y llama al caso de uso
 * de {@code application}; el producer implementa un puerto de publicacion. La clave de cada mensaje
 * es el {@code vehicleId}, para conservar el orden por vehiculo.
 *
 * <p>Fase 6: alertas y KPIs (P10).
 */
package com.promethea.atlas.waypoint.alert.infrastructure.messaging;
