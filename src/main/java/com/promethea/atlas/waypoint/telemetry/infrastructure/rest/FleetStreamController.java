package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import org.springframework.web.bind.annotation.RestController;

/*
ESQUELETO · FleetStreamController
Qué es     Controlador SSE de P11: abre el stream de la flota para el navegador.
Lo usan    El mapa de la Fase 5, con @microsoft/fetch-event-source: el EventSource nativo no puede
           mandar la cabecera Authorization.
Declara    `@RestController public class FleetStreamController`
Rutas      GET /fleet/stream   200 text/event-stream; 401 sin token; 403 sin VER_OPERACION
Orden      Dentro del cuerpo: 1 campo y constructor, 2 stream.
Terminaste FleetStreamControllerTests pasa entera. Al terminar, borra este comentario.
Concepto   Server-Sent Events. Una respuesta HTTP que no termina: el servidor escribe un evento
           tras otro, cada uno con su id y su data. Si la conexión se corta, el navegador
           reconecta y manda el último id en la cabecera Last-Event-ID.
Ojo        Antes de escribir el método, agrega la regla en SecurityConfig y la fila en
           AuthorizationMatrixTests: sin regla, denyAll lo cierra con 403, y la prueba que exige
           una regla por ruta falla.
*/
@RestController
public class FleetStreamController {

    /*
    1 · Campo y constructor
    Campos    StreamDeFlota stream, `private final`.
    */

    /*
    2 · stream
    Firma     @GetMapping(path = "/fleet/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
              public Flux<ServerSentEvent<EventoDeFlotaResponse>> stream(
                  @RequestHeader(name = "Last-Event-ID", required = false) @Nullable Long ultimoId)
    Hace      1. Flux<EventoDeFlota> eventos: stream.abrir(ultimoId).
              2. Cada evento se convierte en un ServerSentEvent con id, nombre y data.
    Ejemplo   Un ServerSentEvent, con un marcador deportivo:
              ServerSentEvent.<Marcador>builder()
                  .id(String.valueOf(gol.numero()))
                  .event("GOL")
                  .data(Marcador.desde(gol))
                  .build();
    Pista     id: String.valueOf(evento.id()); event: evento.tipo().name(); data:
              EventoDeFlotaResponse.desde(evento).
    Ojo       Lleva @Operation y un @ApiResponse por cada código de Rutas, como los demás
              controladores.
    Sin decidir G-WPT-015: el permiso se comprueba al abrir y no después; un token que vence con el
              stream abierto sigue recibiendo. G-WPT-014: no hay límite de streams por usuario.
    */
}
