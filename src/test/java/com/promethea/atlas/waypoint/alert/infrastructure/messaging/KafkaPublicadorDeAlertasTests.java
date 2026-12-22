package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.promethea.atlas.waypoint.KafkaDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import reactor.test.StepVerifier;
import tools.jackson.databind.json.JsonMapper;

/** Publica una alerta en un Kafka embebido y la lee del topic. */
@Import({
    TestcontainersConfiguration.class,
    KafkaDePrueba.class,
    KafkaPublicadorDeAlertasTests.Topics.class
})
@SpringBootTest
class KafkaPublicadorDeAlertasTests {

    private static final Duration LIMITE = Duration.ofSeconds(20);

    @TestConfiguration(proxyBeanMethods = false)
    static class Topics {

        @Bean
        NewTopic alertas() {
            return TopicBuilder.name("alerts.events").partitions(6).build();
        }
    }

    @Autowired KafkaPublicadorDeAlertas publicador;

    @Autowired ConsumerFactory<String, String> consumidores;

    @Autowired JsonMapper json;

    private static Alert guardada(UUID vehicleId, AlertType tipo, UUID deliveryId) {
        OffsetDateTime ahora = OffsetDateTime.parse("2026-12-15T10:00:00Z");
        return new Alert(
                UUID.randomUUID(),
                vehicleId,
                deliveryId,
                tipo,
                AlertSeverity.HIGH,
                AlertStatus.ACTIVE,
                ahora,
                ahora,
                null,
                null,
                null);
    }

    /* Lee alerts.events desde el principio hasta encontrar el registro de ese vehículo. */
    private ConsumerRecord<String, String> leer(UUID vehicleId) {
        List<ConsumerRecord<String, String>> encontrados = new ArrayList<>();
        try (Consumer<String, String> consumidor =
                consumidores.createConsumer("alertas-" + UUID.randomUUID(), null)) {
            consumidor.subscribe(List.of("alerts.events"));
            await().atMost(LIMITE)
                    .untilAsserted(
                            () -> {
                                for (ConsumerRecord<String, String> registro :
                                        consumidor.poll(Duration.ofMillis(500))) {
                                    if (vehicleId.toString().equals(registro.key())) {
                                        encontrados.add(registro);
                                    }
                                }
                                assertThat(encontrados).isNotEmpty();
                            });
        }
        return encontrados.get(0);
    }

    @Test
    void publicaConLaClaveVehicleId() {
        UUID vehicleId = UUID.randomUUID();

        StepVerifier.create(publicador.publicar(guardada(vehicleId, AlertType.SPEEDING, null)))
                .verifyComplete();

        assertThat(leer(vehicleId).key()).isEqualTo(vehicleId.toString());
    }

    @Test
    void elCuerpoCumpleElContrato() {
        UUID conEntrega = UUID.randomUUID();
        UUID sinEntrega = UUID.randomUUID();
        UUID entrega = UUID.randomUUID();

        StepVerifier.create(
                        publicador.publicar(
                                guardada(conEntrega, AlertType.DELIVERY_DELAYED, entrega)))
                .verifyComplete();
        StepVerifier.create(publicador.publicar(guardada(sinEntrega, AlertType.SPEEDING, null)))
                .verifyComplete();

        var primero = json.readTree(leer(conEntrega).value());
        var segundo = json.readTree(leer(sinEntrega).value());
        assertThat(primero.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(primero.get("deliveryId").asString()).isEqualTo(entrega.toString());
        assertThat(segundo.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(segundo.get("deliveryId").isNull()).isTrue();
        assertThat(segundo.size()).isEqualTo(7);
    }
}
