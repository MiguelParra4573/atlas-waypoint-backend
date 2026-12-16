package com.promethea.atlas.waypoint.simulator.infrastructure.kafka;

import com.promethea.atlas.waypoint.simulator.domain.ConfiguracionDeRuido;
import com.promethea.atlas.waypoint.simulator.infrastructure.arranque.SimuladorProperties;
import java.time.Duration;

/** Propiedades de prueba que solo cambian el topic y sus particiones. */
final class Propiedades {

    private Propiedades() {}

    static SimuladorProperties conTopic(String topic) {
        return conTopic(topic, 6);
    }

    static SimuladorProperties conTopic(String topic, int particiones) {
        return new SimuladorProperties(
                false,
                1,
                42,
                Duration.ofSeconds(1),
                Duration.ofMillis(10),
                Duration.ofMillis(20),
                topic,
                particiones,
                ConfiguracionDeRuido.sinRuido());
    }
}
