package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Un marcador del mapa: la última posición de un vehículo, tal como la recibe el frontend. */
public record UltimaPosicionResponse(
        UUID vehicleId,
        OffsetDateTime ts,
        BigDecimal lat,
        BigDecimal lon,
        @Nullable BigDecimal speedKmh,
        @Nullable Short headingDeg) {

    /*
    ESQUELETO · UltimaPosicionResponse
    Ya está    Los componentes.
    Orden      1 desde.
    Terminaste FleetSnapshotControllerTests pasa. Al terminar, borra este comentario.

    1 · desde
    Firma     public static UltimaPosicionResponse desde(UltimaPosicion posicion)
    Hace      Copia los seis valores.
    Por qué   El controlador no devuelve objetos de application ni de dominio: lo verifica ArchUnit.
    */
}
