package com.promethea.atlas.waypoint.kpi.domain;

/**
 * KPI 1, entregas a tiempo: cuántas de las cerradas en el rango llegaron dentro de su ventana. Una
 * entrega que pasó por {@code DELAYED} y terminó {@code DELIVERED} cuenta como fuera de tiempo.
 *
 * @param aTiempo {@code DELIVERED} con {@code actual_arrival_at <= planned_end}
 * @param cerradas todas las {@code DELIVERED} del rango
 */
public record CumplimientoDeEntregas(long aTiempo, long cerradas) {

    /** Porcentaje de 0 a 100; con cero cerradas es 0, no un error. */
    public double porcentaje() {
        if (cerradas == 0) {
            return 0;
        }
        return (double) aTiempo * 100 / cerradas;
    }
}
