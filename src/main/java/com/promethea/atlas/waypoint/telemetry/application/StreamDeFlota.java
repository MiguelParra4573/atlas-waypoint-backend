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
    Hace      1. Flux<EventoDeFlota> vivos: eventos.suscribir().
              2. Si ultimoId no es null, los vivos con id mayor: así un evento ya visto no se
                 repite si la reconexión se empalma mal.
              3. Devuelve degradar(vivos).
    Operadores
      .filter(evento -> evento.id() > ultimoId)
          Deja pasar solo los eventos posteriores al último que vio el navegador.
    Sin decidir G-WPT-039: reenviar lo ocurrido durante el corte. El sink no guarda historia, así
              que hoy lo perdido en el corte no vuelve. El reenvío iría aquí, delante de los vivos,
              con Flux.concat(perdidos, vivos).
    */

    /*
    3 · degradar
    Firma     Flux<EventoDeFlota> degradar(Flux<EventoDeFlota> eventos)
    Tipo      Del paquete, sin public: lo usa abrir, y la prueba lo llama directo.
    Hace      Devuelve eventos.onBackpressureLatest(): si el navegador no da abasto, se queda con
              el último y descarta los intermedios.
    Sin decidir G-WPT-040: onBackpressureLatest descarta el último de todos, no el último de cada
              vehículo. La otra opción es agrupar por vehicleId y quedarse con la última de cada
              uno por segundo (sample de 1 s). Aquí va el punto de cambio.
    */
}
