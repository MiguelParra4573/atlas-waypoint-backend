package com.promethea.atlas.waypoint.kpi.application;

import com.promethea.atlas.waypoint.kpi.domain.DistanciaRecorrida;
import com.promethea.atlas.waypoint.kpi.domain.Kpis;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import com.promethea.atlas.waypoint.kpi.domain.TiempoDetenido;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Caso de uso de P16: los KPIs de un rango, desde la caché o recalculados. Solo consulta: no emite
 * eventos ni alertas. Con la caché guardada 30 s, el cálculo corre como máximo dos veces por minuto
 * por rango, sin importar cuántos usuarios abran el dashboard.
 */
@Service
public class KpiService {

    private static final Duration VIGENCIA = Duration.ofSeconds(30);

    private final EntregasCerradas entregas;
    private final HistorialDeMovimiento historial;
    private final FlotaOperativa flota;
    private final EntregasAtrasadas atrasadas;
    private final AlertasDelRango alertas;
    private final CacheDeKpis cache;
    private final Clock reloj;
    private final KpisProperties propiedades;

    public KpiService(
            EntregasCerradas entregas,
            HistorialDeMovimiento historial,
            FlotaOperativa flota,
            EntregasAtrasadas atrasadas,
            AlertasDelRango alertas,
            CacheDeKpis cache,
            Clock reloj,
            KpisProperties propiedades) {
        this.entregas = entregas;
        this.historial = historial;
        this.flota = flota;
        this.atrasadas = atrasadas;
        this.alertas = alertas;
        this.cache = cache;
        this.reloj = reloj;
        this.propiedades = propiedades;
    }

    /** Los KPIs del rango: de la caché si siguen vigentes; si no, se recalculan y se guardan. */
    public Mono<Kpis> consultar(RangoDeKpis rango) {
        // Sin decidir G-WPT-046: si Redis falla, el error de la caché sale tal cual.
        return cache.leer(rango)
                .switchIfEmpty(
                        Mono.defer(
                                () ->
                                        calcular(rango)
                                                .flatMap(
                                                        kpis ->
                                                                cache.guardar(kpis, VIGENCIA)
                                                                        .thenReturn(kpis))));
    }

    private Mono<Kpis> calcular(RangoDeKpis rango) {
        // Sin decidir G-WPT-020: si Postgres falla, el error sale tal cual.
        return Mono.zip(
                        entregas.cumplimiento(rango),
                        historial.muestras(rango).collectList(),
                        flota.utilizacion(),
                        atrasadas.contar(),
                        alertas.resumen(rango))
                .map(
                        tupla ->
                                new Kpis(
                                        rango,
                                        tupla.getT1(),
                                        DistanciaRecorrida.km(
                                                tupla.getT2(), propiedades.velocidadMaximaKmh()),
                                        TiempoDetenido.sumar(tupla.getT2()),
                                        tupla.getT3(),
                                        tupla.getT4(),
                                        tupla.getT5(),
                                        OffsetDateTime.now(reloj)));
    }
}
