package com.promethea.atlas.waypoint.telemetry.domain;

import java.time.OffsetDateTime;

/**
 * El rango efectivo del recorrido (etapa 3 de P12): el que pidió el usuario o las últimas 2 horas.
 * {@code hasta} es exclusivo, igual que en {@code PositionRepository.findRecorrido}.
 */
public record RangoDeRecorrido(OffsetDateTime desde, OffsetDateTime hasta) {

    /*
    ESQUELETO · RangoDeRecorrido
    Qué es     Record de dominio. Ya están los componentes.
    Orden      1 resolver.
    Terminaste RangoDeRecorridoTests pasa entera. Al terminar, borra este comentario.

    1 · resolver
    Firma     public static RangoDeRecorrido resolver(@Nullable OffsetDateTime desde,
                  @Nullable OffsetDateTime hasta, OffsetDateTime ahora, Duration porDefecto,
                  @Nullable Duration maximo)
    Tipo      Fábrica estática: RangoDeRecorrido.resolver(...).
    Hace      1. Si los dos son nulos: new RangoDeRecorrido(ahora.minus(porDefecto), ahora).
              2. Si falta uno solo: hasta nulo es ahora; desde nulo es hasta.minus(porDefecto).
              3. Si hasta no es posterior a desde: RangoInvalidoException("hasta debe ser
                 posterior a desde").
              4. Si maximo no es nulo y Duration.between(desde, hasta) lo supera:
                 RangoInvalidoException("Reduce el rango: el máximo es " + maximo).
              5. Devuelve el rango.
    Sin decidir G-WPT-041: el máximo no tiene valor. Llega nulo y el paso 4 no corre; cuando se
              decida, es una propiedad y este método no cambia.
    Pista     Duration.between(desde, hasta).compareTo(maximo) > 0 dice si se pasa.
    */
}
