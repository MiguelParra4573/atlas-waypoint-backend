package com.promethea.atlas.waypoint;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.EmbeddedKafkaKraftBroker;
import org.springframework.test.context.DynamicPropertyRegistrar;

/**
 * Un broker de Kafka real, embebido en la JVM de la prueba, y {@code
 * spring.kafka.bootstrap-servers} apuntando a él. No usa Testcontainers: con Podman, el contenedor
 * {@code apache/kafka} anuncia {@code 0.0.0.0} y no arranca. Va aparte de {@link
 * TestcontainersConfiguration} para que solo lo levanten las pruebas que lo usan:
 * {@code @Import({TestcontainersConfiguration.class, KafkaDePrueba.class})}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class KafkaDePrueba {

    @Bean(destroyMethod = "destroy")
    EmbeddedKafkaBroker kafka() {
        EmbeddedKafkaKraftBroker broker = new EmbeddedKafkaKraftBroker(1, 6);
        broker.afterPropertiesSet();
        return broker;
    }

    @Bean
    DynamicPropertyRegistrar kafkaEnLasPruebas(EmbeddedKafkaBroker kafka) {
        return registro ->
                registro.add("spring.kafka.bootstrap-servers", kafka::getBrokersAsString);
    }
}
