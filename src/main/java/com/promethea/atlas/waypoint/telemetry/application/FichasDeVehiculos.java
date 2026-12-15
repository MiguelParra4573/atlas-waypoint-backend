package com.promethea.atlas.waypoint.telemetry.application;

/*
ESQUELETO · FichasDeVehiculos
Qué es     Puerto de salida: los datos del panel de un vehículo, sin su posición (etapa 1 de P12).
Lo usan    DetalleDeVehiculoService. Lo implementa FichasDeVehiculosAdapter.
Concepto   Modelo de lectura. Una consulta hecha a la medida de una pantalla, que junta varias
           tablas de una vez. telemetry lee vehicle, delivery y driver con SQL en vez de llamar a
           fleet y delivery: así no depende de sus clases ni arma un ciclo entre módulos.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · buscar
Firma     Mono<FichaDeVehiculo> buscar(UUID vehicleId)
Devuelve  La ficha, con entrega y conductor nulos si no tiene. Vacío si el vehículo no existe.
*/
public interface FichasDeVehiculos {}
