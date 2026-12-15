package com.promethea.atlas.waypoint.telemetry.application;

/*
ESQUELETO · FlotaConocida
Qué es     Puerto de salida: pregunta si un vehículo existe (etapa 3 de P09).
Lo usan    IngestaDeTelemetria. Lo implementa FlotaConocidaAdapter.
Concepto   Puerto. Una interfaz que dice qué necesita el caso de uso sin decir cómo se consigue:
           telemetry no importa nada de fleet, y la prueba del caso de uso lo simula con un mock.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · existe
Firma     Mono<Boolean> existe(UUID vehicleId)
Devuelve  true o false, nunca vacío. Un error de la base sale tal cual: es transitorio y se
          reintenta.
*/
public interface FlotaConocida {}
