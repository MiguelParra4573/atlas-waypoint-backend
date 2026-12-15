package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import org.springframework.stereotype.Component;

/*
ESQUELETO · TelemetriaConsumer
Qué es     Adaptador de entrada: lee cada mensaje de telemetry.raw y se lo pasa a la ingesta
           (etapas 1, 2 y 9 de P09).
Declara    `@Component public class TelemetriaConsumer`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 recibir.
Terminaste TelemetriaConsumerTests pasa entera. Al terminar, borra este comentario.
Concepto   Offset. La posición de un mensaje en su partición. Confirmarlo le dice a Kafka "hasta
           aquí está procesado": si la aplicación se reinicia, sigue desde ahí. Por eso se confirma
           solo cuando el Mono de recibir termina, es decir, con la posición ya en la base.
*/
@Component
public class TelemetriaConsumer {

    /*
    1 · Campos y constructor
    Campos    IngestaDeTelemetria ingesta, JsonMapper json (de tools.jackson.databind.json, lo crea
              Spring Boot) y MeterRegistry metricas, `private final`. Y un Counter duplicados:
              metricas.counter("telemetria.duplicados"), creado una vez en el constructor.
    */

    /*
    2 · recibir
    Firma     @KafkaListener(topics = "${waypoint.telemetry.topic}")
              public Mono<Void> recibir(ConsumerRecord<String, String> registro)
    Hace      1. TelemetryEvent evento: json.readValue(registro.value(), TelemetryEvent.class). Si
                 lanza JacksonException, MensajeInvalidoException con esa causa.
              2. Position posicion: evento.aPosicion().
              3. ingesta.ingerir(posicion); si da DUPLICADA, duplicados.increment().
              4. .then(): el Mono termina vacío y Spring confirma el offset.
    Operadores
      Mono.fromCallable(() -> leer(registro))
          Convierte el paso 1 y el 2 en un Mono: una excepción de ahí sale como error del Mono.
      .doOnNext(resultado -> ...)
          Mira el resultado sin cambiarlo: aquí, para contar el duplicado.
    Por qué   Un error de este Mono llega al DefaultErrorHandler de KafkaIngestaConfig: él decide
              si reintentar o mandar a telemetry.dlt.
    Ojo       La partición no se bloquea: un mensaje irrecuperable va al DLT y el offset avanza.
    */
}
