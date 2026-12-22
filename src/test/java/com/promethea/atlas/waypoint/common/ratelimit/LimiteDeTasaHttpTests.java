package com.promethea.atlas.waypoint.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

/** El 429 de POST /auth/login y de GET /fleet/stream, con Redis real. */
@Import({TestcontainersConfiguration.class, RedisDePrueba.class})
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "waypoint.rate-limit.activo=true",
            "waypoint.rate-limit.login-por-ip=4",
            "waypoint.rate-limit.login-por-correo=2",
            "waypoint.rate-limit.stream-por-usuario=2"
        })
@AutoConfigureWebTestClient
class LimiteDeTasaHttpTests {

    @Autowired WebTestClient client;

    @Autowired DatabaseCleaner limpiador;
    @Autowired ReactiveStringRedisTemplate redis;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
        redis.keys("ratelimit:*").flatMap(redis::delete).blockLast();
    }

    private WebTestClient.ResponseSpec login(String correo) {
        return client.post()
                .uri("/auth/login")
                .bodyValue(Map.of("email", correo, "password", "mala"))
                .exchange();
    }

    @Test
    void elTercerIntentoConElMismoCorreoDa429() {
        String correo = UUID.randomUUID() + "@flota.com";
        login(correo).expectStatus().isUnauthorized();
        login(correo.toUpperCase()).expectStatus().isUnauthorized();

        login(correo)
                .expectStatus()
                .isEqualTo(429)
                .expectHeader()
                .exists("Retry-After")
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("RATE_LIMITED")
                .jsonPath("$.status")
                .isEqualTo(429);
    }

    @Test
    void elTopeDeLaIpCuentaAunConCorreosDistintos() {
        for (int i = 0; i < 4; i++) {
            login(UUID.randomUUID() + "@flota.com").expectStatus().isUnauthorized();
        }

        login(UUID.randomUUID() + "@flota.com").expectStatus().isEqualTo(429);
    }

    @Test
    void laTerceraAperturaDelStreamDa429() {
        for (int i = 0; i < 2; i++) {
            client.get()
                    .uri("/fleet/stream")
                    .accept(MediaType.TEXT_EVENT_STREAM)
                    .exchange()
                    .expectStatus()
                    .isOk();
        }

        var respuesta =
                client.get()
                        .uri("/fleet/stream")
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .exchange()
                        .expectStatus()
                        .isEqualTo(429)
                        .expectHeader()
                        .exists("Retry-After")
                        .returnResult(String.class);

        assertThat(respuesta.getResponseHeaders().getFirst("Retry-After")).isNotBlank();
    }
}
