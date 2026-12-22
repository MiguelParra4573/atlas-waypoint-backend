package com.promethea.atlas.waypoint.telemetry.domain;

import java.time.Duration;
import java.time.OffsetDateTime;
import org.jspecify.annotations.Nullable;

/**
 * El rango efectivo del recorrido (etapa 3 de P12): el que pidió el usuario o las últimas 2 horas.
 * {@code hasta} es exclusivo, igual que en {@code PositionRepository.findRecorrido}.
 */
public record RangoDeRecorrido(OffsetDateTime desde, OffsetDateTime hasta) {

    /**
     * Resuelve el rango: completa el extremo que falta con {@code ahora} y {@code porDefecto},
     * rechaza el rango invertido y, si hay {@code maximo} (G-WPT-041 sin decidir: llega nulo), el
     * que lo supera.
     */
    public static RangoDeRecorrido resolver(
            @Nullable OffsetDateTime desde,
            @Nullable OffsetDateTime hasta,
            OffsetDateTime ahora,
            Duration porDefecto,
            @Nullable Duration maximo) {
        OffsetDateTime fin = hasta != null ? hasta : ahora;
        OffsetDateTime inicio = desde != null ? desde : fin.minus(porDefecto);
        if (!fin.isAfter(inicio)) {
            throw new RangoInvalidoException("hasta debe ser posterior a desde");
        }
        if (maximo != null && Duration.between(inicio, fin).compareTo(maximo) > 0) {
            throw new RangoInvalidoException("Reduce el rango: el máximo es " + maximo);
        }
        return new RangoDeRecorrido(inicio, fin);
    }
}
