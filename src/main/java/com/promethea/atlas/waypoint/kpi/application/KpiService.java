package com.promethea.atlas.waypoint.kpi.application;

import org.springframework.stereotype.Service;

/*
ESQUELETO · KpiService
Qué es     Caso de uso de P16: los cuatro KPIs de un rango, desde la caché o recalculados.
Lo usan    KpiController.
Declara    `@Service public class KpiService`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 consultar, 3 calcular.
Terminaste KpiServiceTests pasa entera. Al terminar, borra este comentario.
Concepto   Caché con vencimiento. Recalcular cuesta cuatro agregaciones sobre tablas grandes.
           Guardando el resultado 30 s, el cálculo corre como máximo dos veces por minuto, sin
           importar cuántos usuarios abran el dashboard (P16, regla 6).
*/
@Service
public class KpiService {

    /*
    1 · Campos y constructor
    Campos    EntregasCerradas entregas, HistorialDeMovimiento historial, FlotaOperativa flota,
              CacheDeKpis cache y Clock reloj, todos `private final`.
    Pista     Y la vigencia: private static final Duration VIGENCIA = Duration.ofSeconds(30);
              El Clock ya es un bean (common/ClockConfig).
    */

    /*
    2 · consultar
    Firma     public Mono<Kpis> consultar(RangoDeKpis rango)
    Hace      1. Lee cache.leer(rango).
              2. Si vino vacío: calcular(rango), lo guarda con cache.guardar(kpis, VIGENCIA) y
                 devuelve esos kpis.
    Operadores
      .switchIfEmpty(Mono.defer(() -> calcular(rango).flatMap(...)))
          defer: sin él, calcular se armaría aunque la caché respondiera.
      cache.guardar(kpis, VIGENCIA).thenReturn(kpis)
          Guarda y después devuelve los kpis, no el vacío de guardar.
    Sin decidir G-WPT-046: si Redis no responde, ¿se recalcula en cada petición o se devuelve
              error? Hoy el error de la caché sale tal cual.
    */

    /*
    3 · calcular
    Firma     private Mono<Kpis> calcular(RangoDeKpis rango)
    Hace      1. Tres consultas a la vez, todas con el mismo rango (regla 1): entregas.cumplimiento,
                 historial.muestras(rango).collectList() y flota.utilizacion().
              2. Con la lista: TiempoDetenido.sumar y DistanciaRecorrida.km.
              3. Arma Kpis con el rango, los cuatro valores y OffsetDateTime.now(reloj).
    Operadores
      Mono.zip(a, b, c).map(tupla -> ...)
          Lanza los tres a la vez y espera a los tres. tupla.getT1(), getT2() y getT3().
    Sin decidir G-WPT-020: si Postgres no responde, el error sale tal cual. Si la caché tenía un
              valor vigente, ya se respondió en el paso 1 de consultar.
    */
}
