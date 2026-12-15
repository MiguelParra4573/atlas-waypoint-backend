package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import org.springframework.stereotype.Component;

/*
ESQUELETO · SinkDeFlotaEnMemoria
Qué es     Adaptador de EventosDeFlota con un sink de Reactor: un repartidor en memoria que entrega
           cada evento a todos los que están escuchando en ese momento.
Declara    `@Component public class SinkDeFlotaEnMemoria implements EventosDeFlota`
Orden      Dentro del cuerpo: 1 campos, 2 publicar, 3 suscribir.
Terminaste SinkDeFlotaEnMemoriaTests pasa entera. Al terminar, borra este comentario.
Concepto   Sink multicast "directBestEffort". Multicast: cada suscriptor recibe todos los eventos,
           sin quitárselos a los demás. Best effort: si un suscriptor no puede recibir ahora, ese
           evento se pierde solo para él, y los demás siguen. Por eso nunca frena a quien publica.
Ojo        Es en memoria: con dos instancias del backend, cada navegador solo vería los eventos
           de la suya (V-WPT-12). El despliegue del MVP es de una instancia.
*/
@Component
public class SinkDeFlotaEnMemoria {

    /*
    1 · Campos
    Campos    private final Sinks.Many<EventoDeFlota> sink =
                  Sinks.many().multicast().directBestEffort();
              private final AtomicLong ultimoId = new AtomicLong();
    */

    /*
    2 · publicar
    Firma     @Override public synchronized void publicar(EventoDeFlota evento)
    Hace      1. EventoDeFlota conId: evento.conId(ultimoId.incrementAndGet()).
              2. sink.tryEmitNext(conId). El resultado dice si alguien lo recibió; ignorarlo está
                 bien: sin oyentes no hay a quién avisar.
    Por qué   synchronized: tryEmitNext falla con FAIL_NON_SERIALIZED si dos hilos emiten a la
              vez, y la ingesta publica desde varios hilos. Además así los ids salen en orden.
    Ojo       Error Prone marca el resultado ignorado: guárdalo en una variable con nombre, por
              ejemplo `var resultado = sink.tryEmitNext(conId);`, aunque no lo uses.
    */

    /*
    3 · suscribir
    Firma     @Override public Flux<EventoDeFlota> suscribir()
    Hace      Devuelve sink.asFlux().
    */
}
