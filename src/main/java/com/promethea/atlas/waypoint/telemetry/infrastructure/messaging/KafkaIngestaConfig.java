package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import com.promethea.atlas.waypoint.telemetry.application.IngestaProperties;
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
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({TelemetriaProperties.class, IngestaProperties.class})
public class KafkaIngestaConfig {

    @Bean
    public DefaultErrorHandler erroresDeIngesta(
            KafkaTemplate<Object, Object> kafka,
            TelemetriaProperties propiedades,
            IngestaProperties ingesta,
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
                        backOff(ingesta));
        manejador.addNotRetryableExceptions(
                MensajeInvalidoException.class, VehiculoDesconocidoException.class);
        return manejador;
    }

    /**
     * Sin espera inicial reintenta de inmediato, como siempre; con ella, la espera se duplica en
     * cada reintento hasta el máximo.
     */
    static BackOff backOff(IngestaProperties ingesta) {
        if (ingesta.reintentos() == 0 || ingesta.backoffInicial().isZero()) {
            return new FixedBackOff(0L, ingesta.reintentos());
        }
        ExponentialBackOffWithMaxRetries backOff =
                new ExponentialBackOffWithMaxRetries(ingesta.reintentos());
        backOff.setInitialInterval(ingesta.backoffInicial().toMillis());
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(
                Math.max(ingesta.backoffInicial().toMillis(), ingesta.backoffMaximo().toMillis()));
        return backOff;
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
