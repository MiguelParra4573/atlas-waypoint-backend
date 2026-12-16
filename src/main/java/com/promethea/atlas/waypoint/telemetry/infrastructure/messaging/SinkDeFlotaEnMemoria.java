package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import org.springframework.stereotype.Component;

/*
ESQUELETO · SinkDeFlotaEnMemoria
Qué es     Adaptador de EventosDeFlota con un sink de Reactor: un repartidor en memoria que entrega
           cada evento a todos los que están escuchando en ese momento.
Declara    `@Component public class SinkDeFlotaEnMemoria implements EventosDeFlota`
Orden      Dentro del cuerpo: 1 campos, 2 publicar, 3 suscribir.
Terminaste SinkDeFlotaEnMemoriaTests pasa entera. Al terminar, borra este comentario.
Concepto   Sink "replay" con límite de tiempo. Cada suscriptor nuevo recibe primero los eventos
           de los últimos 30 s y luego los que lleguen. El sink guarda esa ventana en memoria, y
           cada suscriptor la lee a su ritmo: uno lento no frena a quien publica (G-WPT-039).
Ojo        Es en memoria: con dos instancias del backend, cada navegador solo vería los eventos
           de la suya (V-WPT-12). El despliegue del MVP es de una instancia.
*/
@Component
public class SinkDeFlotaEnMemoria {

    /*
    1 · Campos y constructores
    Campos    static final Duration VENTANA = Duration.ofSeconds(30);
              private final Sinks.Many<EventoDeFlota> sink;
              private final AtomicLong ultimoId = new AtomicLong();
    Hace      Dos constructores:
              - @Autowired public SinkDeFlotaEnMemoria(): llama a this(VENTANA). Es el que usa
                Spring; el @Autowired le dice cuál de los dos elegir.
              - SinkDeFlotaEnMemoria(Duration ventana), del paquete: la prueba lo usa con 1 s
                para no esperar 30. Crea sink = Sinks.many().replay().limit(ventana).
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
    Firma     @Override public Flux<EventoDeFlota> suscribir(@Nullable Long ultimoId)
    Hace      1. long desde: ultimoId si no es null; si es null, this.ultimoId.get(), el último
                 publicado, para no reenviarle la ventana a quien no la pidió.
              2. Devuelve sink.asFlux().filter(evento -> evento.id() > desde).
    Por qué   El sink entrega primero la ventana de 30 s y luego lo nuevo; el filter deja solo lo
              que el navegador todavía no vio.
    Ojo       Un corte de más de 30 s pierde lo más viejo. El frontend recarga GET /fleet/snapshot
              al reconectar tras un corte largo, o tras un reinicio del servidor (G-WPT-039).
    */
}
