package com.promethea.atlas.waypoint.common.observabilidad;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Lo que raspa Prometheus: el label de aplicación y los buckets de latencia HTTP. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@AutoConfigureMetrics
class MetricasExpuestasTests {

    @Autowired WebTestClient client;

    @Test
    void prometheusRespondeDesdeLaRedInterna() {
        client.get()
                .uri("/actuator/prometheus")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .value(
                        cuerpo ->
                                org.assertj.core.api.Assertions.assertThat(cuerpo)
                                        .contains("application=\"atlas-waypoint-backend\""));
    }

    @Test
    void laLatenciaHttpTieneHistograma() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();

        // WebFlux registra la muestra de http.server.requests al completar la respuesta, en otro
        // hilo: el raspado inmediato puede llegar antes. Se reintenta hasta que aparezca.
        org.awaitility.Awaitility.await()
                .atMost(java.time.Duration.ofSeconds(5))
                .untilAsserted(
                        () ->
                                client.get()
                                        .uri("/actuator/prometheus")
                                        .exchange()
                                        .expectBody(String.class)
                                        .value(
                                                cuerpo ->
                                                        org.assertj.core.api.Assertions.assertThat(
                                                                        cuerpo)
                                                                .contains(
                                                                        "http_server_requests_seconds_bucket")));
    }
}
