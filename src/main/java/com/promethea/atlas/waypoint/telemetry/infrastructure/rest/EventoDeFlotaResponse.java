package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import java.util.Map;
import java.util.UUID;

/**
 * El {@code data} de cada evento del stream. El id no va aquí: viaja en el campo {@code id} del
 * evento SSE, que es el que el navegador devuelve en {@code Last-Event-ID}. El contrato con el
 * frontend no está decidido (G-WPT-023).
 */
public record EventoDeFlotaResponse(String tipo, UUID vehicleId, Map<String, Object> datos) {

    /*
    ESQUELETO · EventoDeFlotaResponse
    Ya está    Los componentes.
    Orden      1 desde.
    Terminaste FleetStreamControllerTests.cadaEventoLlegaConSuId pasa. Al terminar, borra este
               comentario.

    1 · desde
    Firma     public static EventoDeFlotaResponse desde(EventoDeFlota evento)
    Hace      tipo: evento.tipo().name(); vehicleId y datos tal cual.
    Por qué   Un controlador nunca devuelve una entidad de dominio: lo verifica ArchUnit.
    */
}
