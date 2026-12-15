package com.promethea.atlas.waypoint.kpi.domain;

import java.time.OffsetDateTime;

/**
 * El periodo sobre el que se calculan los cuatro KPIs: el mismo para todos, para que sean
 * comparables (P16, regla 1). Desde incluido, hasta excluido.
 */
public record RangoDeKpis(OffsetDateTime desde, OffsetDateTime hasta) {

    /*
    ESQUELETO · RangoDeKpis
    Qué es     Record de dominio. Ya están los componentes.
    Orden      1 constructor compacto.
    Terminaste RangoDeKpisTests pasa entera. Al terminar, borra este comentario.
    Sin decidir G-WPT-043: cuál es el rango por defecto (la propuesta es el día operativo) y si hay
               un largo máximo. Este record no lo decide: solo exige que el rango tenga sentido.

    1 · Constructor compacto
    Firma     public RangoDeKpis { ... }
    Hace      Si hasta no es posterior a desde, IllegalArgumentException("El rango de KPIs
              termina antes de empezar").
    Pista     hasta.isAfter(desde)
    Igual a   El constructor compacto de AppUser, en security.
    */
}
