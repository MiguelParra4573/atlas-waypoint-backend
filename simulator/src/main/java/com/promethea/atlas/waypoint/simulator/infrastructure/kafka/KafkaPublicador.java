package com.promethea.atlas.waypoint.simulator.infrastructure.kafka;

import com.promethea.atlas.waypoint.simulator.application.PublicadorDeTelemetria;
import com.promethea.atlas.waypoint.simulator.domain.Lectura;
import com.promethea.atlas.waypoint.simulator.infrastructure.arranque.SimuladorProperties;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Escribe la lectura como JSON en {@code telemetry.raw}, con el {@code vehicleId} en texto como
 * clave: Kafka manda a la misma partición todos los mensajes con la misma clave y ahí conserva su
 * orden.
 *
 * <p>Espera la confirmación de cada envío con {@code join()}: sin eso, el reporte contaría mensajes
 * que quizás no llegaron. Bloquear está bien, porque corre en un hilo virtual. Reintentos y tiempos
 * de espera son los de Kafka por defecto hasta decidir G-WPT-020 y G-WPT-046.
 */
@Component
public class KafkaPublicador implements PublicadorDeTelemetria {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;
    private final String topic;

    public KafkaPublicador(
            KafkaTemplate<String, String> kafka, JsonMapper json, SimuladorProperties propiedades) {
        this.kafka = kafka;
        this.json = json;
        this.topic = propiedades.topic();
    }

    @Override
    public void publicar(Lectura lectura) {
        String valor = json.writeValueAsString(TelemetryEvent.desde(lectura));
        kafka.send(topic, lectura.vehicleId().toString(), valor).join();
    }
}
