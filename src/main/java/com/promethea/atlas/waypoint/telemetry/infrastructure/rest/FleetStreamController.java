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
    1 · Campos y constructor
    Campos    StreamDeFlota stream y Clock clock, `private final`. El Clock ya es un bean
              (common/ClockConfig): con él la prueba controla la hora.
    */

    /*
    2 · stream
    Firma     @GetMapping(path = "/fleet/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
              public Flux<ServerSentEvent<EventoDeFlotaResponse>> stream(
                  @RequestHeader(name = "Last-Event-ID", required = false) @Nullable Long ultimoId,
                  @AuthenticationPrincipal Jwt jwt)
    Hace      1. Duration vigencia: Duration.between(clock.instant(), vence), con vence =
                 Objects.requireNonNull(jwt.getExpiresAt()).
              2. Flux<EventoDeFlota> eventos: stream.abrir(ultimoId).take(vigencia). take con una
                 duración cierra el stream al cumplirse: así se corta al vencer el token
                 (G-WPT-015), y el navegador reabre con un token nuevo tras el refresh.
              3. Cada evento se convierte en un ServerSentEvent con id, nombre y data.
    Ejemplo   Un ServerSentEvent, con un marcador deportivo:
              ServerSentEvent.<Marcador>builder()
                  .id(String.valueOf(gol.numero()))
                  .event("GOL")
                  .data(Marcador.desde(gol))
                  .build();
    Pista     id: String.valueOf(evento.id()); event: evento.tipo().nombre(); data:
              EventoDeFlotaResponse.desde(evento).
    Ojo       Lleva @Operation y un @ApiResponse por cada código de Rutas, como los demás
              controladores.
    Límite    Sin tope de streams por usuario: G-WPT-014 se aplazó a la Fase 7.
    */
}
