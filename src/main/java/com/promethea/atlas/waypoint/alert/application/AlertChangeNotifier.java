package com.promethea.atlas.waypoint.alert.application;

/*
ESQUELETO · AlertChangeNotifier
Qué es     Puerto de salida: avisar que una alerta cambió de estado, al topic alerts.events y al
           sink del stream SSE (eventos de P15).
Lo usan    AlertService, cuando exista un adaptador.
Sin decidir G-WPT-022: alerts.events no tiene consumidor, así que publicar ahí hoy no tiene a
           quién servir. G-WPT-023: el evento del sink SSE no tiene nombre ni contrato, y el sink
           lo crea P11. G-WPT-046: qué hacer si el aviso falla después del UPDATE.
           Hasta decidirlos no hay adaptador: escribe la firma y no lo inyectes en AlertService,
           porque Spring no encontraría ninguna implementación y la aplicación no arrancaría.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · cambio
Firma     Mono<Void> cambio(Alert alerta)
Devuelve  Vacío cuando el aviso salió. Lleva alertId, vehicleId, type, el estado nuevo y, si
          aplica, acknowledgedBy.
*/
public interface AlertChangeNotifier {}
