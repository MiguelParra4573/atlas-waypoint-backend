package com.promethea.atlas.waypoint.simulator.infrastructure.kafka;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.simulator.application.FuenteDeFlota;
import java.time.Duration;
import java.util.UUID;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** La precondición de P08, contra un Kafka real, embebido en la JVM de la prueba. */
@EmbeddedKafka
@SpringBootTest(
        properties = {
            "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
            "simulador.correr-al-arrancar=false",
            "spring.kafka.consumer.auto-offset-reset=earliest"
        })
class VerificadorDeTopicTests {

    @Autowired KafkaAdmin admin;

    /** No hay adaptador real (G-WPT-033), y Simulacion lo pide al arrancar Spring. */
    @MockitoBean FuenteDeFlota fuente;

    @Test
    void topicConSeisParticionesPasa() {
        String topic = crear(6);

        assertThatNoException().isThrownBy(() -> verificador(topic, 6).verificar());
    }

    @Test
    void topicConOtrasParticionesFalla() {
        String topic = crear(2);

        assertThatThrownBy(() -> verificador(topic, 6).verificar())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2 particiones");
    }

    @Test
    void sinTopicFalla() {
        assertThatThrownBy(() -> verificador("no-existe-" + UUID.randomUUID(), 6).verificar())
                .isInstanceOf(RuntimeException.class);
    }

    private String crear(int particiones) {
        String topic = "verificar." + UUID.randomUUID();
        admin.createOrModifyTopics(new NewTopic(topic, particiones, (short) 1));
        esperarQueExista(topic);
        return topic;
    }

    /** El topic recién creado tarda un momento en verse en los metadatos del broker. */
    private void esperarQueExista(String topic) {
        long limite = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (true) {
            try {
                admin.describeTopics(topic);
                return;
            } catch (KafkaException e) {
                if (System.nanoTime() > limite) {
                    throw e;
                }
                Thread.onSpinWait();
            }
        }
    }

    private VerificadorDeTopic verificador(String topic, int particiones) {
        return new VerificadorDeTopic(admin, Propiedades.conTopic(topic, particiones));
    }
}
