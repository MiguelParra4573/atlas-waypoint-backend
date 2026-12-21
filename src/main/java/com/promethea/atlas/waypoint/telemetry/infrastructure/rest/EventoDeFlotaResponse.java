package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import java.util.Map;
import java.util.UUID;

/**
 * El {@code data} de cada evento del stream. El id no va aquí: viaja en el campo {@code id} del
 * evento SSE, que es el que el navegador devuelve en {@code Last-Event-ID}. Contrato con el
 * frontend decidido en G-WPT-023: lleva {@code schemaVersion}, como los mensajes de Kafka.
 */
public record EventoDeFlotaResponse(
        int schemaVersion, String tipo, UUID vehicleId, Map<String, Object> datos) {

    public static EventoDeFlotaResponse desde(EventoDeFlota evento) {
        return new EventoDeFlotaResponse(
                1, evento.tipo().nombre(), evento.vehicleId(), evento.datos());
    }
}
