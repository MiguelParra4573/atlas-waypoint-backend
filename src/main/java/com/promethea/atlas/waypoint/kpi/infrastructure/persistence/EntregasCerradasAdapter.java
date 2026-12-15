package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · EntregasCerradasAdapter
Qué es     Adaptador de EntregasCerradas: el KPI 1 en una sola consulta sobre delivery.
Declara    `@Component public class EntregasCerradasAdapter implements EntregasCerradas`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 cumplimiento.
Terminaste EntregasCerradasAdapterTests pasa entera. Al terminar, borra este comentario.
Concepto   DatabaseClient. Es SQL a mano sobre la misma conexión reactiva de los repositorios:
           se escribe la consulta, se le pasan los parámetros con bind y se lee cada fila.
*/
@Component
public class EntregasCerradasAdapter {

    /*
    1 · Campos y constructor
    Campos    private final DatabaseClient db;  lo crea Spring Boot
    */

    /*
    2 · cumplimiento
    Firma     @Override public Mono<CumplimientoDeEntregas> cumplimiento(RangoDeKpis rango)
    Hace      1. La consulta, con el rango completo y no solo desde:
                 SELECT count(*) FILTER (WHERE actual_arrival_at <= planned_end) AS a_tiempo,
                        count(*) AS cerradas
                 FROM delivery
                 WHERE status = 'DELIVERED'
                   AND actual_arrival_at >= :desde AND actual_arrival_at < :hasta
              2. bind de desde y hasta con los del rango.
              3. Cada fila a new CumplimientoDeEntregas(a_tiempo, cerradas), los dos Long.
    Ejemplo   Una consulta con parámetros y una fila de resultado, con libros:
              return db.sql("SELECT count(*) AS total FROM libro WHERE autor = :autor")
                      .bind("autor", autor)
                      .map((fila, meta) -> fila.get("total", Long.class))
                      .one();
    Por qué   count(*) siempre devuelve una fila, también con cero entregas: el KPI da 0 y no
              falla (regla 5). El FILTER deja fuera a la que llegó tarde aunque haya pasado por
              DELAYED (regla 4).
    Igual a   DeliveryRepository.calcularCumplimiento, en delivery: la misma consulta, sin hasta.
    */
}
