package com.promethea.atlas.waypoint.telemetry.application;

/*
ESQUELETO · UltimasDelHistorial
Qué es     Puerto de salida: la última posición de cada vehículo leída del histórico en Postgres.
           Es el camino de recuperación de P10, etapa 3: solo se usa cuando Redis viene vacío.
Lo usan    SnapshotDeFlota. Lo implementa UltimasDelHistorialAdapter.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · ultimaPorVehiculo
Firma     Flux<UltimaPosicion> ultimaPorVehiculo()
Devuelve  Una por cada vehículo que publicó alguna vez, la más reciente. Un vehículo que nunca
          publicó no sale. Error si la base falla.
*/
public interface UltimasDelHistorial {}
