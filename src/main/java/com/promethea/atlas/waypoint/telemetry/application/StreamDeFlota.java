package com.promethea.atlas.waypoint.telemetry.application;

import org.springframework.stereotype.Service;

/*
ESQUELETO · StreamDeFlota
Qué es     Caso de uso de P11: el flujo de eventos que recibe un navegador, desde que abre el stream
           hasta que lo cierra.
Lo usan    FleetStreamController.
Declara    `@Service public class StreamDeFlota`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 abrir, 3 degradar.
Terminaste StreamDeFlotaTests pasa entera. Al terminar, borra este comentario.
Concepto   Flux sin fin. Mientras el navegador esté conectado, el Flux sigue entregando eventos;
           termina cuando el navegador corta, y Spring cancela la suscripción solo.
*/
@Service
public class StreamDeFlota {

    /*
    1 · Campos y constructor
    Campos    EventosDeFlota eventos, `private final`.
    */

    /*
    2 · abrir
    Firma     public Flux<EventoDeFlota> abrir(@Nullable Long ultimoId)
    Devuelve  Los eventos desde ahora. ultimoId es el Last-Event-ID del navegador, o null.
    Hace      1. Flux<EventoDeFlota> eventos: this.eventos.suscribir(ultimoId). El reenvío de lo
                 perdido en el corte y el descarte de lo ya visto los hace el sink (G-WPT-039).
              2. Devuelve degradar(eventos).
    */

    /*
    3 · degradar
    Firma     Flux<EventoDeFlota> degradar(Flux<EventoDeFlota> eventos)
    Tipo      Del paquete, sin public: lo usa abrir, y la prueba lo llama directo.
    Hace      Devuelve eventos.onBackpressureLatest(): si el navegador no da abasto, se queda con
              el último y descarta los intermedios.
    Decidido  G-WPT-040: onBackpressureLatest, y no sample de 1 s, para entregar cada
              actualización en menos de 1 s.
    Ojo       Se queda con el último evento de todos, no con el último de cada vehículo: un cliente
              muy lento puede saltarse vehículos. Lo corrige la recarga del snapshot.
    */
}
