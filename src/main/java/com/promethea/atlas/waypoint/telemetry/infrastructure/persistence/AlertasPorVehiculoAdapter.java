package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · AlertasPorVehiculoAdapter
Qué es     Adaptador de AlertasPorVehiculo: lee la tabla alert con SQL.
Declara    `@Component public class AlertasPorVehiculoAdapter implements AlertasPorVehiculo`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 delVehiculo.
Terminaste AlertasPorVehiculoAdapterTests pasa entera. Al terminar, borra este comentario.
Igual a    FichasDeVehiculosAdapter, en este paquete.
*/
@Component
public class AlertasPorVehiculoAdapter {

    /*
    1 · Campos y constructor
    Campos    private final DatabaseClient db;
    */

    /*
    2 · delVehiculo
    Firma     @Override public Flux<AlertaDelVehiculo> delVehiculo(UUID vehicleId)
    Hace      SELECT id, type, severity, status, triggered_at, resolved_at FROM alert
              WHERE vehicle_id = :id ORDER BY triggered_at DESC; cada fila a un AlertaDelVehiculo
              con .map, y .all() para el Flux.
    Por qué   Es la consulta de AlertRepository.findByVehicleIdOrderByTriggeredAtDesc, escrita aquí
              para no importar nada de alert.
    */
}
