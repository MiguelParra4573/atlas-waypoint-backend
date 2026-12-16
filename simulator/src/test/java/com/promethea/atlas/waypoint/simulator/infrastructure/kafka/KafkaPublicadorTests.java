package com.promethea.atlas.waypoint.simulator.infrastructure.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.simulator.application.FuenteDeFlota;
import com.promethea.atlas.waypoint.simulator.domain.Lectura;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.json.JsonMapper;

/**
 * Contra un Kafka real, embebido en la JVM de la prueba con {@code @EmbeddedKafka}. Cada prueba usa
 * su propio topic, con las seis particiones de {@code telemetry.raw}, para no leer lo que publicó
 * la otra.
 */
@EmbeddedKafka
@SpringBootTest(
        properties = {
            "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
            "simulador.correr-al-arrancar=false",
            "spring.kafka.consumer.auto-offset-reset=earliest"
        })
class KafkaPublicadorTests {

    private static final Instant AHORA = Instant.parse("2026-12-15T10:00:00Z");

    @Autowired KafkaAdmin admin;
    @Autowired ConsumerFactory<String, String> consumidores;
    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired JsonMapper json;

    /** No hay adaptador real (G-WPT-033), y Simulacion lo pide al arrancar Spring. */
    @MockitoBean FuenteDeFlota fuente;

    @Test
    void elMismoVehiculoCaeEnLaMismaParticion() {
        String topic = topicNuevo();
        KafkaPublicador publicador = publicadorEn(topic);
        UUID uno = UUID.randomUUID();
        UUID dos = UUID.randomUUID();

        for (int i = 0; i < 10; i++) {
            publicador.publicar(lectura(uno, i));
            publicador.publicar(lectura(dos, i));
        }

        List<ConsumerRecord<String, String>> registros = leer(topic, 20);
        for (UUID vehiculo : List.of(uno, dos)) {
            List<ConsumerRecord<String, String>> suyos =
                    registros.stream().filter(r -> r.key().equals(vehiculo.toString())).toList();
            assertThat(suyos).hasSize(10);
            Set<Integer> particiones =
                    suyos.stream().map(ConsumerRecord::partition).collect(Collectors.toSet());
            assertThat(particiones).hasSize(1);
            List<Long> offsets = suyos.stream().map(ConsumerRecord::offset).toList();
            assertThat(offsets).isSorted();
        }
    }

    @Test
    void elMensajeLlevaSchemaVersionYLaClave() {
        String topic = topicNuevo();
        UUID vehiculo = UUID.randomUUID();

        publicadorEn(topic).publicar(lectura(vehiculo, 0));

        ConsumerRecord<String, String> registro = leer(topic, 1).get(0);
        assertThat(registro.key()).isEqualTo(vehiculo.toString());
        TelemetryEvent evento = json.readValue(registro.value(), TelemetryEvent.class);
        assertThat(evento).isEqualTo(TelemetryEvent.desde(lectura(vehiculo, 0)));
        assertThat(registro.value())
                .contains("\"schemaVersion\":1")
                .contains("\"ts\":\"2026-12-15T10:00:00Z\"");
    }

    private KafkaPublicador publicadorEn(String topic) {
        return new KafkaPublicador(kafka, json, Propiedades.conTopic(topic));
    }

    private String topicNuevo() {
        String topic = "telemetry.raw." + UUID.randomUUID();
        admin.createOrModifyTopics(new NewTopic(topic, 6, (short) 1));
        return topic;
    }

    private List<ConsumerRecord<String, String>> leer(String topic, int cuantos) {
        List<ConsumerRecord<String, String>> registros = new ArrayList<>();
        try (Consumer<String, String> consumidor =
                consumidores.createConsumer(UUID.randomUUID().toString(), "prueba")) {
            consumidor.subscribe(List.of(topic));
            long limite = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (registros.size() < cuantos && System.nanoTime() < limite) {
                KafkaTestUtils.getRecords(consumidor, Duration.ofSeconds(2))
                        .forEach(registros::add);
            }
        }
        return registros;
    }

    private static Lectura lectura(UUID vehiculo, int segundo) {
        return new Lectura(vehiculo, AHORA.plusSeconds(segundo), -12.05, -77.04, 50, 90);
    }
}
