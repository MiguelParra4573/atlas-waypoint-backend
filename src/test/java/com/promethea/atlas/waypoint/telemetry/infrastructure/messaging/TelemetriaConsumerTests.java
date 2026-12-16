package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.KafkaDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.infrastructure.persistence.PositionRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;

@Import({
    TestcontainersConfiguration.class,
    KafkaDePrueba.class,
    TelemetriaConsumerTests.Topics.class
})
@SpringBootTest(properties = "spring.kafka.listener.auto-startup=true")
class TelemetriaConsumerTests {

    private static final Duration LIMITE = Duration.ofSeconds(20);

    /* Los topics existen antes de que arranque el consumidor: KafkaAdmin los crea al iniciar. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Topics {

        @Bean
        NewTopic telemetriaCruda() {
            return TopicBuilder.name("telemetry.raw").partitions(6).build();
        }

        @Bean
        NewTopic telemetriaDlt() {
            return TopicBuilder.name("telemetry.dlt").partitions(1).build();
        }
    }

    @Autowired KafkaTemplate<String, String> kafka;

    @Autowired ConsumerFactory<String, String> consumidores;

    @Autowired PositionRepository posiciones;

    @Autowired VehicleRepository vehiculos;

    @Autowired DatabaseCleaner limpiador;

    @Autowired MeterRegistry metricas;

    UUID vehiculo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo =
                Objects.requireNonNull(
                        Objects.requireNonNull(
                                        vehiculos
                                                .save(VehicleRows.nueva("KAF001", "TRUCK", 5000))
                                                .block())
                                .id());
    }

    private static String mensaje(UUID vehiculo, Instant ts) {
        return """
        {"schemaVersion":1,"vehicleId":"%s","ts":"%s","lat":-12.05,"lon":-77.04,\
        "speedKmh":40,"headingDeg":90}\
        """
                .formatted(vehiculo, ts);
    }

    private void publicar(String clave, String valor) {
        kafka.send("telemetry.raw", clave, valor).join();
    }

    private double contador(String nombre) {
        return metricas.counter(nombre).count();
    }

    private long filas() {
        return Objects.requireNonNull(posiciones.count().block());
    }

    /* Lee telemetry.dlt desde el principio y se queda con los registros que contienen la marca. */
    private List<ConsumerRecord<String, String>> enElDlt(String... marcas) {
        List<ConsumerRecord<String, String>> encontrados = new ArrayList<>();
        try (Consumer<String, String> consumidor =
                consumidores.createConsumer("dlt-" + UUID.randomUUID(), null)) {
            consumidor.subscribe(List.of("telemetry.dlt"));
            await().atMost(LIMITE)
                    .untilAsserted(
                            () -> {
                                for (ConsumerRecord<String, String> registro :
                                        consumidor.poll(Duration.ofMillis(500))) {
                                    for (String marca : marcas) {
                                        if (registro.value() != null
                                                && registro.value().contains(marca)) {
                                            encontrados.add(registro);
                                        }
                                    }
                                }
                                assertThat(encontrados).hasSize(marcas.length);
                            });
        }
        return encontrados;
    }

    @Test
    void ingiereYDescartaLosDuplicados() {
        double duplicadosAntes = contador("telemetria.duplicados");
        Instant inicio = Instant.parse("2026-01-01T00:00:00Z");

        for (int i = 0; i < 10; i++) {
            publicar(vehiculo.toString(), mensaje(vehiculo, inicio.plusSeconds(i)));
        }
        publicar(vehiculo.toString(), mensaje(vehiculo, inicio.plusSeconds(3)));
        publicar(vehiculo.toString(), mensaje(vehiculo, inicio.plusSeconds(7)));

        await().atMost(LIMITE)
                .untilAsserted(
                        () -> {
                            assertThat(filas()).isEqualTo(10);
                            assertThat(contador("telemetria.duplicados") - duplicadosAntes)
                                    .isEqualTo(2);
                        });
    }

    @Test
    void jsonInvalidoYVehiculoDesconocidoVanAlDlt() {
        double dltAntes = contador("telemetria.dlt");
        String roto = "no es json " + UUID.randomUUID();
        UUID inventado = UUID.randomUUID();

        publicar(vehiculo.toString(), roto);
        publicar(inventado.toString(), mensaje(inventado, Instant.parse("2026-01-01T00:00:00Z")));
        publicar(vehiculo.toString(), mensaje(vehiculo, Instant.parse("2026-01-01T00:00:00Z")));

        assertThat(enElDlt(roto, inventado.toString())).hasSize(2);
        await().atMost(LIMITE)
                .untilAsserted(
                        () -> {
                            assertThat(filas()).isEqualTo(1);
                            assertThat(contador("telemetria.dlt") - dltAntes).isEqualTo(2);
                        });
    }

    @Test
    void elDltLlevaCausaParticionYOffset() {
        String roto = "no es json " + UUID.randomUUID();

        publicar(vehiculo.toString(), roto);

        ConsumerRecord<String, String> registro = enElDlt(roto).getFirst();
        assertThat(registro.headers().lastHeader("kafka_dlt-original-partition")).isNotNull();
        assertThat(registro.headers().lastHeader("kafka_dlt-original-offset")).isNotNull();
        assertThat(registro.headers().lastHeader("kafka_dlt-exception-message")).isNotNull();
    }

    @Test
    void lasDosHorasQuedanSeparadas() {
        Instant ts = Instant.parse("2026-01-01T00:00:00Z");

        publicar(vehiculo.toString(), mensaje(vehiculo, ts));

        await().atMost(LIMITE).until(() -> filas() == 1);
        Position guardada = Objects.requireNonNull(posiciones.findAll().blockFirst());
        assertThat(guardada.ts().toInstant()).isEqualTo(ts);
        assertThat(Objects.requireNonNull(guardada.ingestedAt()).toInstant()).isAfter(ts);
    }
}
