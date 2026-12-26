package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.KafkaDePrueba;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.telemetry.infrastructure.rest.FlotaDePrueba.Dispositivo;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.Disposable;

/**
 * Punta a punta de la ingesta HTTP (Fase 10), con Postgres y Redis reales y un Kafka embebido: un
 * celular que manda {@code POST /ingesta/osmand} con el JSON de Traccar Client termina en la tabla
 * {@code position} y como evento {@code position} del stream SSE, pasando por {@code telemetry.raw}
 * y la ingesta de siempre.
 */
@Import({
    TestcontainersConfiguration.class,
    KafkaDePrueba.class,
    RedisDePrueba.class,
    IngestaHttpPuntaAPuntaTests.Topics.class
})
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.kafka.listener.auto-startup=true",
            "waypoint.outbox.activo=true",
            "waypoint.outbox.periodo=100ms",
            "waypoint.telemetry.ventana-lote=50ms"
        })
@AutoConfigureWebTestClient
class IngestaHttpPuntaAPuntaTests {

    private static final Duration LIMITE = Duration.ofSeconds(30);
    private static final String IMEI = "490154203237518";
    private static final ParameterizedTypeReference<ServerSentEvent<EventoDeFlotaResponse>> SSE =
            new ParameterizedTypeReference<>() {};

    @TestConfiguration(proxyBeanMethods = false)
    static class Topics {

        @Bean
        org.apache.kafka.clients.admin.NewTopic telemetriaCruda() {
            return TopicBuilder.name("telemetry.raw").partitions(6).build();
        }

        @Bean
        org.apache.kafka.clients.admin.NewTopic telemetriaDlt() {
            return TopicBuilder.name("telemetry.dlt").partitions(1).build();
        }

        @Bean
        org.apache.kafka.clients.admin.NewTopic alertas() {
            return TopicBuilder.name("alerts.events").partitions(1).build();
        }

        @Bean
        org.apache.kafka.clients.admin.NewTopic entregas() {
            return TopicBuilder.name("deliveries.events").partitions(1).build();
        }
    }

    @Autowired KafkaListenerEndpointRegistry consumidores;
    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ReactiveStringRedisTemplate redis;

    private Dispositivo dispositivo;
    private final List<ServerSentEvent<EventoDeFlotaResponse>> recibidos =
            new CopyOnWriteArrayList<>();
    private Disposable conexion;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        redis.execute(c -> c.serverCommands().flushAll()).blockLast();
        dispositivo = FlotaDePrueba.completo(client, IMEI, "ABC-100");
        await().atMost(LIMITE)
                .untilAsserted(
                        () ->
                                assertThat(consumidores.getListenerContainers())
                                        .isNotEmpty()
                                        .allSatisfy(IngestaHttpPuntaAPuntaTests::conParticiones));
    }

    @AfterEach
    void cerrar() {
        if (conexion != null) {
            conexion.dispose();
        }
    }

    private static void conParticiones(MessageListenerContainer contenedor) {
        assertThat(contenedor.getAssignedPartitions()).isNotEmpty();
    }

    private void abrirStream() {
        conexion =
                client.mutate()
                        .responseTimeout(Duration.ofMinutes(2))
                        .build()
                        .get()
                        .uri("/fleet/stream")
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .returnResult(SSE)
                        .getResponseBody()
                        .subscribe(recibidos::add);
        await().atMost(LIMITE).until(() -> !recibidos.isEmpty());
    }

    private long guardadas() {
        return Objects.requireNonNull(
                db.sql("SELECT count(*) AS n FROM position")
                        .map(fila -> fila.get("n", Long.class))
                        .one()
                        .block());
    }

    private boolean hayPosicion(Instant ts) {
        return recibidos.stream()
                .filter(e -> "position".equals(e.event()))
                .map(e -> Objects.requireNonNull(e.data()))
                .anyMatch(
                        e ->
                                dispositivo.vehicleId().equals(e.vehicleId())
                                        && ts.equals(
                                                OffsetDateTime.parse(
                                                                String.valueOf(e.datos().get("ts")))
                                                        .toInstant()));
    }

    @Test
    void unPostDeTraccarClientLlegaAPositionYAlStream() {
        abrirStream();
        Instant ts = Instant.now().minusSeconds(2).truncatedTo(ChronoUnit.MILLIS);
        String cuerpo =
                """
                {"device_id":"%s","location":{"timestamp":"%s","coords":{"latitude":-12.05,
                "longitude":-77.04,"speed":10,"heading":90,"accuracy":8},"battery":{"level":0.8}}}
                """
                        .formatted(IMEI, ts);

        FlotaDePrueba.sinJwt(client)
                .post()
                .uri("/ingesta/osmand?token=" + dispositivo.token())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo)
                .exchange()
                .expectStatus()
                .isOk();

        await().atMost(LIMITE).until(() -> guardadas() == 1);
        await().atMost(LIMITE).until(() -> hayPosicion(ts));
        Map<String, Object> fila =
                Objects.requireNonNull(
                        db.sql("SELECT lat, lon, speed_kmh, heading_deg FROM position")
                                .map(
                                        f ->
                                                Map.<String, Object>of(
                                                        "lat", f.get("lat", Double.class),
                                                        "lon", f.get("lon", Double.class),
                                                        "speed", f.get("speed_kmh", Double.class),
                                                        "heading",
                                                                f.get(
                                                                        "heading_deg",
                                                                        Integer.class)))
                                .one()
                                .block());
        assertThat(fila).containsEntry("lat", -12.05).containsEntry("lon", -77.04);
        assertThat((Double) fila.get("speed")).isEqualTo(36.0);
        assertThat(fila.get("heading")).isEqualTo(90);
    }

    @Test
    void elMismoPostRepetidoNoDuplicaLaPosicion() {
        Instant ts = Instant.now().minusSeconds(2).truncatedTo(ChronoUnit.MILLIS);
        String consulta =
                "/ingesta/osmand?id=%s&lat=-12.05&lon=-77.04&timestamp=%d&speed=5&token=%s"
                        .formatted(IMEI, ts.getEpochSecond(), dispositivo.token());

        for (int i = 0; i < 2; i++) {
            FlotaDePrueba.sinJwt(client).get().uri(consulta).exchange().expectStatus().isOk();
        }

        await().atMost(LIMITE).until(() -> guardadas() >= 1);
        await().during(Duration.ofSeconds(2)).atMost(LIMITE).until(() -> guardadas() == 1);
    }
}
