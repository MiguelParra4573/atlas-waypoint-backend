package com.promethea.atlas.waypoint.kpi.domain;

import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Los KPIs de un rango, calculados juntos y a la misma hora. Es lo que se guarda en la caché y lo
 * que sale por la API.
 *
 * @param kmRecorridos suma haversine de tramos válidos; descarta saltos de GPS (G-WPT-042)
 * @param calculadoEn cuándo se agregó: con la caché, puede ser hasta 30 s antes de la respuesta
 */
public record Kpis(
        RangoDeKpis rango,
        CumplimientoDeEntregas entregas,
        double kmRecorridos,
        Duration tiempoDetenido,
        UtilizacionDeFlota utilizacion,
        long entregasAtrasadas,
        ResumenDeAlertas alertas,
        OffsetDateTime calculadoEn) {}
