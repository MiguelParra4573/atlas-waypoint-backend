package com.promethea.atlas.waypoint.telemetry.application;

/*
ESQUELETO · EventosDeFlota
Qué es     Puerto: el canal en memoria por el que la ingesta y los demás procesos avisan cambios, y
           del que lee el stream SSE (P11).
Lo usan    StreamDeFlota lo lee. Publican IngestaDeTelemetria (P09), y más adelante P13, P14 y P15.
           Lo implementa SinkDeFlotaEnMemoria.
Concepto   Puerto con dos lados. Quien publica no sabe quién escucha, y quien escucha no sabe quién
           publica: los dos solo conocen esta interfaz.
Terminaste Compila con las dos firmas escritas. Al terminar, borra este comentario.

1 · publicar
Firma     void publicar(EventoDeFlota evento)
Devuelve  Nada y nunca bloquea: si nadie escucha, o un oyente va lento, el evento se pierde para
          él. Así un navegador lento no frena la ingesta (regla 1 de P11).

2 · suscribir
Firma     Flux<EventoDeFlota> suscribir()
Devuelve  Un Flux que no termina: cada evento publicado desde que te suscribes, ya con su id.
          No trae lo anterior.
*/
public interface EventosDeFlota {}
