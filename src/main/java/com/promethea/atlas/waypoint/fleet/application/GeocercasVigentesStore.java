package com.promethea.atlas.waypoint.fleet.application;

/*
ESQUELETO · GeocercasVigentesStore
Qué es     Puerto de salida: las geocercas que vigilan a un vehículo, para P14.
Lo usan    ZonasDeVehiculos. Lo implementa GeocercasVigentesAdapter.
Ojo        No lo agregues a GeofenceStore: es otra pregunta, de otro proceso.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · vigentesPara
Firma     Flux<Geofence> vigentesPara(UUID vehicleId)
Devuelve  Las geocercas activas asignadas al vehículo en vehicle_geofence, más las activas con
          fleet_wide = true (G-WPT-029). Vacío si no le aplica ninguna.
*/
public interface GeocercasVigentesStore {}
