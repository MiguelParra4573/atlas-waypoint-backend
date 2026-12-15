package com.promethea.atlas.waypoint.telemetry.application;

/*
ESQUELETO · HistorialDePosiciones
Qué es     Puerto de salida: guarda una posición en el histórico, por lotes (etapas 4 y 8).
Lo usan    IngestaDeTelemetria. Lo implementa LoteDePosiciones.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · guardar
Firma     Mono<Boolean> guardar(Position posicion)
Devuelve  true si quedó una fila nueva; false si ya había una con el mismo (vehicleId, ts).
          Termina cuando el lote que la contiene se escribió: así el offset de Kafka no se
          confirma antes de que la posición esté en la base. Error si la base falla.
*/
public interface HistorialDePosiciones {}
