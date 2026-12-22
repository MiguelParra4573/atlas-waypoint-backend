package com.promethea.atlas.waypoint.common.outbox;

import java.util.UUID;

/**
 * Una fila de {@code outbox}: el evento ya serializado y el topic al que irá, que sale del tipo de
 * agregado.
 *
 * @param id viaja como cabecera {@code eventId}; el consumidor deduplica por ella
 * @param aggregateType {@code ALERT} o {@code DELIVERY}; decide el topic
 * @param eventType {@code ALERT_CREATED}, {@code ALERT_ACKNOWLEDGED}, {@code ALERT_RESOLVED} o
 *     {@code DELIVERY_STATUS_CHANGED}
 * @param messageKey la clave de Kafka: el {@code vehicleId}, o el id de la entrega si no tiene
 *     vehículo, para conservar el orden por vehículo dentro de la partición
 * @param payload el JSON del mensaje
 */
public record OutboxMensaje(
        UUID id,
        String aggregateType,
        UUID aggregateId,
        String eventType,
        String messageKey,
        String payload) {

    public static final String ALERT = "ALERT";
    public static final String DELIVERY = "DELIVERY";

    /** Un mensaje nuevo, con id propio. */
    public static OutboxMensaje nuevo(
            String aggregateType,
            UUID aggregateId,
            String eventType,
            String messageKey,
            String payload) {
        return new OutboxMensaje(
                UUID.randomUUID(), aggregateType, aggregateId, eventType, messageKey, payload);
    }
}
