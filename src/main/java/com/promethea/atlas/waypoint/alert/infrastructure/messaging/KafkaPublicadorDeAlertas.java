package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import com.promethea.atlas.waypoint.alert.application.AlertasProperties;
import com.promethea.atlas.waypoint.alert.application.PublicadorDeAlertas;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Adaptador de {@link PublicadorDeAlertas}: manda cada alerta nueva a {@code alerts.events}. La
 * clave es el {@code vehicleId}, para conservar el orden por vehículo.
 *
 * <p>Sin decidir G-WPT-046: si el envío falla, la alerta ya está guardada y no se vuelve a
 * publicar. G-WPT-022: hoy ningún proceso lee este topic.
 */
@Component
public class KafkaPublicadorDeAlertas implements PublicadorDeAlertas {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;
    private final AlertasProperties propiedades;

    public KafkaPublicadorDeAlertas(
            KafkaTemplate<String, String> kafka, JsonMapper json, AlertasProperties propiedades) {
        this.kafka = kafka;
        this.json = json;
        this.propiedades = propiedades;
    }

    @Override
    public Mono<Void> publicar(Alert alerta) {
        return Mono.fromCallable(() -> json.writeValueAsString(AlertaCreadaEvent.de(alerta)))
                .flatMap(
                        cuerpo ->
                                Mono.fromFuture(
                                        () ->
                                                kafka.send(
                                                        propiedades.topic(),
                                                        alerta.vehicleId().toString(),
                                                        cuerpo)))
                .then();
    }
}
