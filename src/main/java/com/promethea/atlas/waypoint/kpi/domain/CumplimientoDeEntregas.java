package com.promethea.atlas.waypoint.kpi.domain;

/**
 * KPI 1, entregas a tiempo: cuántas de las cerradas en el rango llegaron dentro de su ventana. Una
 * entrega que pasó por {@code DELAYED} y terminó {@code DELIVERED} cuenta como fuera de tiempo.
 *
 * @param aTiempo {@code DELIVERED} con {@code actual_arrival_at <= planned_end}
 * @param cerradas todas las {@code DELIVERED} del rango
 */
public record CumplimientoDeEntregas(long aTiempo, long cerradas) {

    /*
    ESQUELETO · CumplimientoDeEntregas
    Qué es     Record de dominio con la fórmula del KPI 1. Ya están los componentes.
    Orden      1 porcentaje.
    Terminaste CumplimientoDeEntregasTests pasa entera. Al terminar, borra este comentario.

    1 · porcentaje
    Firma     public double porcentaje()
    Devuelve  De 0 a 100. Con cero cerradas, 0 y no un error (P16, regla 5).
    Hace      Si cerradas es 0, devuelve 0; si no, aTiempo * 100 / cerradas, en double.
    Ojo       (double) aTiempo * 100 / cerradas. Sin el cast, la división es entera: 2 de 3 da 66
              y no 66,67.
    Igual a   DeliveryRepository.CumplimientoEntregas.porcentaje, en delivery: la misma cuenta.
    */
}
