package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import com.promethea.atlas.waypoint.telemetry.application.IngestaDeTelemetria;
import com.promethea.atlas.waypoint.telemetry.application.ResultadoDeIngesta;
import com.promethea.atlas.waypoint.telemetry.domain.MensajeInvalidoException;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class TelemetriaConsumer {

    private final IngestaDeTelemetria ingesta;
    private final JsonMapper json;
    private final Counter duplicados;

    public TelemetriaConsumer(
            IngestaDeTelemetria ingesta, JsonMapper json, MeterRegistry metricas) {
        this.ingesta = ingesta;
        this.json = json;
        this.duplicados = metricas.counter("telemetria.duplicados");
    }

    @KafkaListener(topics = "${waypoint.telemetry.topic}")
    public Mono<Void> recibir(ConsumerRecord<String, String> registro) {
        return Mono.fromCallable(
                        () -> {
                            TelemetryEvent evento;
                            try {
                                evento = json.readValue(registro.value(), TelemetryEvent.class);
                            } catch (JacksonException e) {
                                throw new MensajeInvalidoException("JSON inválido", e);
                            }
                            return evento.aPosicion();
                        })
                .flatMap(posicion -> ingesta.ingerir(posicion))
                .doOnNext(
                        resultado -> {
                            if (resultado == ResultadoDeIngesta.DUPLICADA) {
                                duplicados.increment();
                            }
                        })
                .then();
    }
}
