package com.promethea.atlas.waypoint.telemetry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.KafkaDePrueba;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.infrastructure.persistence.AlertRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import com.promethea.atlas.waypoint.telemetry.infrastructure.persistence.PositionRepository;
import com.promethea.atlas.waypoint.telemetry.infrastructure.rest.EventoDeFlotaResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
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
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.Disposable;

/**
 * Punta a punta de la telemetría (Fase 8), con Postgres y Redis reales y un Kafka embebido (el de
 * Testcontainers no arranca con Podman, ver {@link KafkaDePrueba}): lo que el simulador publica en
 * {@code telemetry.raw}, con su contrato, termina guardado en {@code position}, en el stream SSE
 * como evento {@code position}, y, si excede el límite, como alerta {@code SPEEDING} que viaja por
 * el outbox y {@code alerts.events} hasta el stream como evento {@code alert}.
 *
 * <p>No depende del reloj: los {@code ts} de las lecturas son fijos y lo único que espera es a que
 * el pipeline termine, con Awaitility y un tope. El barrido de {@code NO_SIGNAL} y el de entregas
 * están apagados por la configuración de pruebas.
 */
@Import({
    TestcontainersConfiguration.class,
    KafkaDePrueba.class,
    RedisDePrueba.class,
    TelemetriaPuntaAPuntaTests.Topics.class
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
class TelemetriaPuntaAPuntaTests {

    private static final Duration LIMITE = Duration.ofSeconds(30);
    private static final Instant INICIO = Instant.parse("2026-12-15T10:00:00Z");
    private static final ParameterizedTypeReference<ServerSentEvent<EventoDeFlotaResponse>> SSE =
            new ParameterizedTypeReference<>() {};

    /**
     * Los topics existen antes de que arranquen los consumidores: KafkaAdmin los crea al iniciar.
     */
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

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired KafkaListenerEndpointRegistry consumidores;
    @Autowired WebTestClient client;
    @Autowired PositionRepository posiciones;
    @Autowired AlertRepository alertas;
    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ReactiveStringRedisTemplate redis;

    private UUID vehiculo;
    private final List<ServerSentEvent<EventoDeFlotaResponse>> recibidos =
            new CopyOnWriteArrayList<>();
    private Disposable conexion;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        redis.execute(c -> c.serverCommands().flushAll()).blockLast();
        vehiculo =
                Objects.requireNonNull(
                        Objects.requireNonNull(
                                        vehiculos
                                                .save(VehicleRows.nueva("E2E001", "TRUCK", 5000))
                                                .block())
                                .id());
        // Los consumidores del stream leen desde el final del topic: hasta que no tengan
        // particiones asignadas, lo que se publique se les pierde.
        await().atMost(LIMITE)
                .untilAsserted(
                        () ->
                                assertThat(consumidores.getListenerContainers())
                                        .isNotEmpty()
                                        .allSatisfy(TelemetriaPuntaAPuntaTests::conParticiones));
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

    /** Abre /fleet/stream autenticado y espera el comentario con que el servidor lo abre. */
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

    /** Publica como el simulador: JSON del contrato telemetry.raw.v1, con clave el vehicleId. */
    private void publicar(int segundo, double velocidad) {
        String mensaje =
                """
                {"schemaVersion":1,"vehicleId":"%s","ts":"%s","lat":-12.05,"lon":-77.04,\
                "speedKmh":%s,"headingDeg":90}\
                """
                        .formatted(vehiculo, INICIO.plusSeconds(segundo), velocidad);
        kafka.send("telemetry.raw", vehiculo.toString(), mensaje);
    }

    private long guardadas() {
        return Objects.requireNonNull(
                db.sql("SELECT count(*) AS n FROM position")
                        .map(fila -> fila.get("n", Long.class))
                        .one()
                        .block());
    }

    private List<ServerSentEvent<EventoDeFlotaResponse>> eventos(String tipo) {
        return recibidos.stream().filter(e -> tipo.equals(e.event())).toList();
    }

    private boolean hayPosicion(Instant ts) {
        return eventos("position").stream()
                .map(e -> Objects.requireNonNull(e.data()).datos())
                .anyMatch(
                        datos ->
                                ts.equals(
                                        OffsetDateTime.parse(String.valueOf(datos.get("ts")))
                                                .toInstant()));
    }

    private boolean hayAlerta(AlertStatus estado) {
        return eventos("alert").stream()
                .map(e -> Objects.requireNonNull(e.data()).datos())
                .anyMatch(
                        datos ->
                                AlertType.SPEEDING.name().equals(datos.get("type"))
                                        && estado.name().equals(datos.get("status")));
    }

    @Test
    void laTelemetriaLlegaAPositionAlStreamYGeneraYResuelveSpeeding() {
        abrirStream();

        // (a) y (b): las posiciones se guardan y la más reciente llega al cliente como evento
        // position. Si la ingesta procesa la de los 5 s antes que la de 0 s, esta última no es
        // "la más nueva" y no se emite (G-WPT-019): por eso se espera la última, no las dos.
        publicar(0, 50);
        publicar(5, 60);
        await().atMost(LIMITE).until(() -> guardadas() == 2);
        await().atMost(LIMITE).until(() -> hayPosicion(INICIO.plusSeconds(5)));
        assertThat(eventos("position"))
                .allSatisfy(
                        e ->
                                assertThat(Objects.requireNonNull(e.data()).vehicleId())
                                        .isEqualTo(vehiculo));
        assertThat(alertas.findByVehicleIdOrderByTriggeredAtDesc(vehiculo).collectList().block())
                .isEmpty();

        // (c): tres lecturas seguidas sobre los 90 km/h de la regla crean SPEEDING, y llega por
        // el outbox y alerts.events como evento alert.
        publicar(10, 120);
        publicar(15, 120);
        publicar(20, 120);
        await().atMost(LIMITE).until(() -> hayAlerta(AlertStatus.ACTIVE));
        var activa = alertas.findByVehicleIdOrderByTriggeredAtDesc(vehiculo).collectList().block();
        assertThat(activa)
                .singleElement()
                .satisfies(
                        a -> {
                            assertThat(a.type()).isEqualTo(AlertType.SPEEDING);
                            assertThat(a.status()).isEqualTo(AlertStatus.ACTIVE);
                        });

        // (d): una lectura bajo el límite la resuelve, y el stream lo cuenta.
        publicar(25, 40);
        await().atMost(LIMITE).until(() -> hayAlerta(AlertStatus.RESOLVED));
        assertThat(alertas.findByVehicleIdOrderByTriggeredAtDesc(vehiculo).collectList().block())
                .singleElement()
                .satisfies(a -> assertThat(a.status()).isEqualTo(AlertStatus.RESOLVED));
        assertThat(guardadas()).isEqualTo(6);
    }

    @Test
    void conRedisVacioElSnapshotLaReconstruyeDesdePosition() {
        publicar(0, 50);
        publicar(5, 60);
        await().atMost(LIMITE).until(() -> guardadas() == 2);
        await().atMost(LIMITE)
                .untilAsserted(() -> assertThat(snapshot()).singleElement().isNotNull());

        // Redis se pierde; la primera petición lo reconstruye con la última posición.
        redis.execute(c -> c.serverCommands().flushAll()).blockLast();
        assertThat(redis.keys("vehicle:*:last").collectList().block()).isEmpty();

        var reconstruido = snapshot();

        assertThat(reconstruido)
                .singleElement()
                .satisfies(
                        p -> {
                            assertThat(p.get("vehicleId")).isEqualTo(vehiculo.toString());
                            assertThat(((Number) p.get("speedKmh")).doubleValue()).isEqualTo(60.0);
                        });
        assertThat(redis.keys("vehicle:*:last").collectList().block()).hasSize(1);
    }

    @SuppressWarnings("unchecked")
    private List<java.util.Map<String, Object>> snapshot() {
        return Objects.requireNonNull(
                client.get()
                        .uri("/fleet/snapshot")
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .returnResult(
                                new ParameterizedTypeReference<
                                        List<java.util.Map<String, Object>>>() {})
                        .getResponseBody()
                        .blockFirst());
    }
}
