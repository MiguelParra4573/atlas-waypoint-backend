package com.promethea.atlas.waypoint.common.outbox;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * {@link EnvioDeOutbox} sobre {@link KafkaTemplate}. {@code send} puede bloquear mientras pide los
 * metadatos del topic, así que corre en {@code boundedElastic} y no en el hilo del relé.
 */
@Component
public class EnvioAKafka implements EnvioDeOutbox {

    /** Cabecera con el id de la fila de outbox, para que el consumidor deduplique. */
    public static final String CABECERA_EVENT_ID = "eventId";

    private final KafkaTemplate<String, String> kafka;

    public EnvioAKafka(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @Override
    public Mono<Void> enviar(String topic, String clave, String payload, UUID eventId) {
        return Mono.defer(
                        () -> {
                            ProducerRecord<String, String> registro =
                                    new ProducerRecord<>(topic, clave, payload);
                            registro.headers()
                                    .add(
                                            CABECERA_EVENT_ID,
                                            eventId.toString().getBytes(StandardCharsets.UTF_8));
                            return Mono.fromFuture(kafka.send(registro));
                        })
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }
}
