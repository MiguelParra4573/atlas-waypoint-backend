package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · UltimasDelHistorialAdapter
Qué es     Adaptador de UltimasDelHistorial sobre la consulta que ya existe,
           PositionRepository.findUltimaPorVehiculo (DISTINCT ON por vehículo).
Declara    `@Component public class UltimasDelHistorialAdapter implements UltimasDelHistorial`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 ultimaPorVehiculo.
Terminaste UltimasDelHistorialAdapterTests pasa. Al terminar, borra este comentario.
*/
@Component
public class UltimasDelHistorialAdapter {

    /*
    1 · Campos y constructor
    Campos    private final PositionRepository repositorio;
    */

    /*
    2 · ultimaPorVehiculo
    Firma     @Override public Flux<UltimaPosicion> ultimaPorVehiculo()
    Hace      repositorio.findUltimaPorVehiculo().map(UltimaPosicion::desde).
    */
}
