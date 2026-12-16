package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import com.promethea.atlas.waypoint.telemetry.application.TelemetriaProperties;
import com.promethea.atlas.waypoint.telemetry.domain.MensajeInvalidoException;
import com.promethea.atlas.waypoint.telemetry.domain.VehiculoDesconocidoException;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ContainerCustomizer;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TelemetriaProperties.class)
public class KafkaIngestaConfig {

    @Bean
    public DefaultErrorHandler erroresDeIngesta(
            KafkaTemplate<Object, Object> kafka,
            TelemetriaProperties propiedades,
            MeterRegistry metricas) {
        DeadLetterPublishingRecoverer alDlt =
                new DeadLetterPublishingRecoverer(
                        kafka, (r, e) -> new TopicPartition(propiedades.topicDlt(), -1));
        DefaultErrorHandler manejador =
                new DefaultErrorHandler(
                        (registro, error) -> {
                            metricas.counter("telemetria.dlt").increment();
                            alDlt.accept(registro, error);
                        },
                        new FixedBackOff(0L, 2L));
        manejador.addNotRetryableExceptions(
                MensajeInvalidoException.class, VehiculoDesconocidoException.class);
        return manejador;
    }

    @Bean
    public ContainerCustomizer<String, String, ConcurrentMessageListenerContainer<String, String>>
            alArrancarElContener() {
        return contenedor -> {
            contenedor.getContainerProperties().setAsyncAcks(true);
            contenedor.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL);
        };
    }
}
