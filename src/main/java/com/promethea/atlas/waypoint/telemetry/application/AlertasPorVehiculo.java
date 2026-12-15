package com.promethea.atlas.waypoint.telemetry.application;

/*
ESQUELETO · AlertasPorVehiculo
Qué es     Puerto de salida: las alertas de un vehículo para el panel (etapa 6 de P12).
Lo usan    DetalleDeVehiculoService. Lo implementa AlertasPorVehiculoAdapter.
Por qué    SQL sobre la tabla alert y no AlertRepository: alert va a depender de telemetry para
           detectar alertas (P14), y si telemetry dependiera de alert habría un ciclo, que
           ArquitecturaTests rechaza.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · delVehiculo
Firma     Flux<AlertaDelVehiculo> delVehiculo(UUID vehicleId)
Devuelve  Abiertas y cerradas, de la más nueva a la más vieja por triggered_at. Vacío si no tiene.
*/
public interface AlertasPorVehiculo {}
