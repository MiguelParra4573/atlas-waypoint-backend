package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import com.promethea.atlas.waypoint.telemetry.application.TelemetriaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/*
ESQUELETO · KafkaIngestaConfig
Qué es     Configuración del consumidor: qué hacer cuando un mensaje falla (etapa 10 de P09).
Declara    Ya está: `@Configuration @EnableConfigurationProperties(TelemetriaProperties.class)`.
Orden      Dentro del cuerpo: 1 erroresDeIngesta, 2 alArrancarElContenedor.
Terminaste TelemetriaConsumerTests.jsonInvalidoYVehiculoDesconocidoVanAlDlt pasa. Al terminar,
           borra este comentario.
Concepto   Dead letter topic. Un topic donde van los mensajes que no se pudieron procesar, con
           cabeceras que dicen por qué y de dónde venían. Se revisan a mano en Kafka UI.
*/
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TelemetriaProperties.class)
public class KafkaIngestaConfig {

    /*
    1 · erroresDeIngesta
    Firma     @Bean public DefaultErrorHandler erroresDeIngesta(KafkaTemplate<Object, Object> kafka,
                  TelemetriaProperties propiedades, MeterRegistry metricas)
    Hace      1. DeadLetterPublishingRecoverer alDlt: con kafka y un destino que siempre es
                 new TopicPartition(propiedades.topicDlt(), -1).
              2. DefaultErrorHandler manejador: new DefaultErrorHandler(recuperador, backOff),
                 donde el recuperador cuenta "telemetria.dlt" en metricas y llama a alDlt.
              3. manejador.addNotRetryableExceptions con MensajeInvalidoException y
                 VehiculoDesconocidoException: al DLT sin reintento.
    Por qué   -1 deja que Kafka elija la partición: telemetry.dlt tiene una sola, y el destino por
              defecto usa la del mensaje original, que puede ser la 5.
    Concepto  Las cabeceras kafka_dlt-original-partition, kafka_dlt-original-offset y
              kafka_dlt-exception-message las pone DeadLetterPublishingRecoverer solo.
    Sin decidir G-WPT-020: cuántos reintentos y con qué espera para un fallo transitorio. Hasta
              decidirlo, new FixedBackOff(0L, 2L): dos reintentos inmediatos, sin espera.
    */

    /*
    2 · alArrancarElContenedor
    Firma     @Bean public ContainerCustomizer<String, String,
                  ConcurrentMessageListenerContainer<String, String>> alArrancarElContenedor()
    Hace      Devuelve una lambda que, a cada contenedor, le pone
              getContainerProperties().setAsyncAcks(true) y setAckMode(AckMode.MANUAL).
    Por qué   Con un listener que devuelve Mono, Spring confirma el offset cuando el Mono termina,
              y para eso necesita estos dos modos. Sin ellos, confirmaría al recibir.
    */
}
