package com.promethea.atlas.waypoint.alert.application;

/*
ESQUELETO · ZonasDelVehiculo
Qué es     Puerto de salida: dónde está un vehículo respecto de sus geocercas. La geometría es de
           fleet; alert solo pregunta.
Lo usan    SpeedingRule y GeofenceExitRule. Lo implementa ZonasDelVehiculoAdapter, que llama a
           ZonasDeVehiculos de fleet.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · situacion
Firma     Mono<SituacionEnZona> situacion(UUID vehicleId, PuntoGeo punto)
Devuelve  Siempre un valor: sin geocercas, tieneZonas en false.
*/
public interface ZonasDelVehiculo {}
