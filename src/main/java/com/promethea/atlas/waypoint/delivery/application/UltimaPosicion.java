package com.promethea.atlas.waypoint.delivery.application;

/*
ESQUELETO · UltimaPosicion
Qué es     Puerto de salida: la última posición conocida de un vehículo. La confirmación de
           entrega la compara contra el radio del destino (P13, etapa 4).
Lo usan    CicloDeEntregaService. Lo implementa UltimaPosicionAdapter.
Concepto   Puerto hacia otro módulo. La posición es de telemetry; delivery no importa sus clases:
           pide lo que necesita por esta interfaz, con su propio record PosicionDeVehiculo.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · de
Firma     Mono<PosicionDeVehiculo> de(UUID vehicleId)
Devuelve  La posición de ts más reciente. Vacío si el vehículo nunca publicó una.
*/
public interface UltimaPosicion {}
