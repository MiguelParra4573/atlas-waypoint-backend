package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · ConsultaDePosicionesAdapter
Qué es     Adaptador de ConsultaDePosiciones sobre PositionRepository, que ya tiene las dos
           consultas escritas y probadas.
Declara    `@Component public class ConsultaDePosicionesAdapter implements ConsultaDePosiciones`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 ultima, 3 recorrido.
Terminaste ConsultaDePosicionesAdapterTests pasa entera. Al terminar, borra este comentario.
*/
@Component
public class ConsultaDePosicionesAdapter {

    /*
    1 · Campos y constructor
    Campos    private final PositionRepository repositorio;
    */

    /*
    2 · ultima
    Firma     @Override public Mono<Position> ultima(UUID vehicleId)
    Hace      repositorio.findFirstByVehicleIdOrderByTsDesc(vehicleId).
    */

    /*
    3 · recorrido
    Firma     @Override public Flux<Position> recorrido(UUID vehicleId, RangoDeRecorrido rango,
                  int limite)
    Hace      repositorio.findRecorrido con vehicleId, rango.desde(), rango.hasta() y limite.
    Por qué   La consulta filtra por vehicle_id y ts, que es el índice único
              uk_position_vehicle_ts: por eso responde rápido aunque la tabla tenga millones de
              filas (criterio 1).
    */
}
