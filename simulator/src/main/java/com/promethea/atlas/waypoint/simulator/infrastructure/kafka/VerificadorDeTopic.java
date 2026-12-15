package com.promethea.atlas.waypoint.simulator.infrastructure.kafka;

import com.promethea.atlas.waypoint.simulator.infrastructure.arranque.SimuladorProperties;
import java.util.Map;
import org.apache.kafka.clients.admin.TopicDescription;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Component;

/**
 * Comprueba antes de la corrida que Kafka responde y que el topic existe con sus particiones
 * (precondición de P08). Sin Kafka no hay nada que simular: mejor fallar al arrancar con un mensaje
 * claro que publicar a ciegas.
 */
@Component
public class VerificadorDeTopic {

    private final KafkaAdmin admin;
    private final SimuladorProperties propiedades;

    public VerificadorDeTopic(KafkaAdmin admin, SimuladorProperties propiedades) {
        this.admin = admin;
        this.propiedades = propiedades;
    }

    /** Si el topic no existe o Kafka no responde, sale la excepción de Kafka tal cual. */
    public void verificar() {
        Map<String, TopicDescription> topics = admin.describeTopics(propiedades.topic());
        TopicDescription topic = topics.get(propiedades.topic());
        if (topic == null) {
            throw new IllegalStateException("No existe el topic " + propiedades.topic());
        }
        int particiones = topic.partitions().size();
        if (particiones != propiedades.particiones()) {
            throw new IllegalStateException(
                    "El topic "
                            + propiedades.topic()
                            + " tiene "
                            + particiones
                            + " particiones y se esperaban "
                            + propiedades.particiones());
        }
    }
}
