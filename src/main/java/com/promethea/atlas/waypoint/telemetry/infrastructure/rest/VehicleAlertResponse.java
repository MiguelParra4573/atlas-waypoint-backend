package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Una alerta en la respuesta de {@code GET /vehicles/{id}/alerts}. */
public record VehicleAlertResponse(
        UUID id,
        String type,
        String severity,
        String status,
        OffsetDateTime triggeredAt,
        @Nullable OffsetDateTime resolvedAt) {

    /*
    ESQUELETO · VehicleAlertResponse
    Ya está    Los componentes.
    Orden      1 desde.
    Terminaste Compila con el método escrito. Al terminar, borra este comentario.

    1 · desde
    Firma     public static VehicleAlertResponse desde(AlertaDelVehiculo alerta)
    Hace      Copia los seis campos.
    */
}
