package com.promethea.atlas.waypoint.delivery.application;

import org.jspecify.annotations.Nullable;

/**
 * Una fila de la lista pegada, tal como llegó. Todo es texto: un dato mal escrito es un error de su
 * fila y no de la petición.
 *
 * @param date AAAA-MM-DD, fecha local de Quito
 * @param cargoKg peso entero en kilos
 * @param windowStart HH:mm; la franja va entera o no va
 * @param lat con {@code lon}, el punto ya elegido: la dirección no se busca
 */
public record FilaPegada(
        @Nullable String date,
        @Nullable String plate,
        @Nullable String code,
        @Nullable String recipient,
        @Nullable String address,
        @Nullable String cargoKg,
        @Nullable String windowStart,
        @Nullable String windowEnd,
        @Nullable String lat,
        @Nullable String lon) {}
