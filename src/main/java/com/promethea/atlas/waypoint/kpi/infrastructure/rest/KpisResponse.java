package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

import java.time.OffsetDateTime;

/**
 * Las cuatro tarjetas del dashboard. Lleva los conteos además de los porcentajes: con {@code
 * entregasCerradas = 0} la UI distingue "0 % porque no hay datos" de "0 % porque todas llegaron
 * tarde" (V-WPT-14).
 *
 * @param kmRecorridos 0 mientras G-WPT-042 no decida la fórmula de distancia
 * @param calculadoEn puede ser hasta 30 s anterior a la respuesta: es la hora del cálculo, no de la
 *     caché
 */
public record KpisResponse(
        OffsetDateTime desde,
        OffsetDateTime hasta,
        double entregasATiempo,
        long entregasCerradas,
        double kmRecorridos,
        long minutosDetenido,
        double utilizacion,
        long vehiculosEnUso,
        long vehiculosOperativos,
        OffsetDateTime calculadoEn) {

    /*
    ESQUELETO · KpisResponse
    Qué es     DTO de respuesta. Ya están los componentes.
    Orden      1 desde.
    Terminaste KpiControllerTests pasa entera. Al terminar, borra este comentario.

    1 · desde
    Firma     public static KpisResponse desde(Kpis kpis)
    Tipo      Fábrica estática: KpisResponse.desde(kpis).
    Hace      Copia cada valor: el rango, entregas().porcentaje() y entregas().cerradas(),
              kmRecorridos, tiempoDetenido().toMinutes(), utilizacion().porcentaje(), enUso(),
              operativos() y calculadoEn.
    Igual a   AccessTokenResponse.desde, en security.
    */
}
