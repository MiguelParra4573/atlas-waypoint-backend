package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

import com.promethea.atlas.waypoint.kpi.domain.Kpis;
import java.time.OffsetDateTime;
import org.jspecify.annotations.Nullable;

/**
 * Las cifras de la torre. Lleva los conteos además de los porcentajes: con {@code entregasCerradas
 * = 0} la UI distingue "0 % porque no hay datos" de "0 % porque todas llegaron tarde" (V-WPT-14).
 *
 * @param kmRecorridos suma haversine de tramos válidos; descarta saltos de GPS (G-WPT-042)
 * @param entregasAtrasadas abiertas ahora y fuera de su ventana
 * @param minutosParaReconocer promedio de las alertas del rango ya reconocidas; nulo si no hay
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
        long entregasAtrasadas,
        long excesosDeVelocidad,
        long salidasDeZona,
        @Nullable Double minutosParaReconocer,
        OffsetDateTime calculadoEn) {

    /** Copia cada valor de los {@link Kpis}; la duración sale en minutos enteros. */
    public static KpisResponse desde(Kpis kpis) {
        return new KpisResponse(
                kpis.rango().desde(),
                kpis.rango().hasta(),
                kpis.entregas().porcentaje(),
                kpis.entregas().cerradas(),
                kpis.kmRecorridos(),
                kpis.tiempoDetenido().toMinutes(),
                kpis.utilizacion().porcentaje(),
                kpis.utilizacion().enUso(),
                kpis.utilizacion().operativos(),
                kpis.entregasAtrasadas(),
                kpis.alertas().excesosDeVelocidad(),
                kpis.alertas().salidasDeZona(),
                kpis.alertas().minutosParaReconocer(),
                kpis.calculadoEn());
    }
}
