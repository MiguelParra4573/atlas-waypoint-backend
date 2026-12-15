package com.promethea.atlas.waypoint.alert.application;

/*
ESQUELETO · AlertStore
Qué es     Puerto de salida: las alertas guardadas (etapa 5 de P14).
Lo usan    DeteccionDeAlertas. Lo implementa AlertStoreAdapter.
Terminaste Compila con las firmas escritas. Al terminar, borra este comentario.

1 · buscarAbierta
Firma     Mono<Alert> buscarAbierta(UUID vehicleId, AlertType type)
Devuelve  La alerta no RESOLVED de ese vehículo y tipo, o vacío.

2 · guardar
Firma     Mono<Alert> guardar(Alert alerta)
Devuelve  La alerta guardada, con id y fechas. Si es nueva y ya hay una abierta del mismo vehículo
          y tipo, DuplicateKeyException: la lanza el índice único parcial
          uk_alert_abierta_por_vehiculo_tipo.
*/
public interface AlertStore {}
