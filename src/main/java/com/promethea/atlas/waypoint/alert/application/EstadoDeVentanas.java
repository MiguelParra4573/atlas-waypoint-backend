package com.promethea.atlas.waypoint.alert.application;

/*
ESQUELETO · EstadoDeVentanas
Qué es     Puerto de salida: el estado por vehículo de las reglas con ventana, SPEEDING y
           LONG_STOP. Vive en Redis y no en memoria, para que un reinicio del servicio no reinicie
           las ventanas (regla 5 de P14, criterio 7).
Lo usan    SpeedingRule y LongStopRule. Lo implementa EstadoDeVentanasRedis.
Terminaste Compila con las firmas escritas. Al terminar, borra este comentario.

1 · sumarExceso
Firma     Mono<Long> sumarExceso(UUID vehicleId)
Devuelve  Cuántas lecturas seguidas sobre el límite lleva el vehículo, contando esta.

2 · inicioDeParada
Firma     Mono<OffsetDateTime> inicioDeParada(UUID vehicleId, OffsetDateTime ahora)
Devuelve  Desde cuándo está detenido. Si no había marca, la guarda con ahora y devuelve ahora.

3 · reiniciar
Firma     Mono<Void> reiniciar(UUID vehicleId, AlertType type)
Devuelve  Vacío cuando borró el contador o la marca de ese tipo.
*/
public interface EstadoDeVentanas {}
