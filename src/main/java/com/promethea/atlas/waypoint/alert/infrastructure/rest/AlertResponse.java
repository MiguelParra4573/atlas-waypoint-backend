package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Una alerta en la respuesta de la API. El controlador nunca devuelve la entidad {@code Alert}. */
public record AlertResponse(
        UUID id,
        UUID vehicleId,
        @Nullable UUID deliveryId,
        String type,
        String severity,
        String status,
        @Nullable OffsetDateTime triggeredAt,
        @Nullable OffsetDateTime lastSeenAt,
        @Nullable UUID acknowledgedBy,
        @Nullable OffsetDateTime acknowledgedAt,
        @Nullable OffsetDateTime resolvedAt) {

    /*
    ESQUELETO · AlertResponse
    Ya está    Los componentes.
    Orden      1 desde.
    Terminaste AlertControllerTests compila y pasa. Al terminar, borra este comentario.

    1 · desde
    Firma     public static AlertResponse desde(Alert alerta)
    Hace      Copia cada componente. Los enumerados van como texto, con name().
    Pista     Objects.requireNonNull(alerta.id()): la alerta que llega aquí ya está guardada, y
              NullAway no lo sabe.
    Igual a   RoleResponse.desde, en security.
    */
}
