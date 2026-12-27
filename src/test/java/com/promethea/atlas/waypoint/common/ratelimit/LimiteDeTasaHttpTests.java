package com.promethea.atlas.waypoint.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.EnumSet;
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

/** El 429 de POST /auth/login, GET /fleet/stream y GET /places, con Redis real. */
@Import({TestcontainersConfiguration.class, RedisDePrueba.class})
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "waypoint.rate-limit.activo=true",
            "waypoint.rate-limit.login-por-ip=4",
            "waypoint.rate-limit.login-por-correo=2",
            "waypoint.rate-limit.stream-por-usuario=2",
            "waypoint.rate-limit.cambio-de-contrasena-por-usuario=2",
            "waypoint.rate-limit.lugares-por-usuario=2"
        })
@AutoConfigureWebTestClient
class LimiteDeTasaHttpTests {

    @Autowired WebTestClient client;

    @Autowired DatabaseCleaner limpiador;
    @Autowired ReactiveStringRedisTemplate redis;
    @Autowired TokensDePrueba tokens;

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

    /** Cada intento cuesta dos cálculos de BCrypt: se cuentan antes de hacerlos. */
    @Test
    void elTercerCambioDeContrasenaDelMismoUsuarioDa429() {
        UUID usuario = UUID.randomUUID();
        cambiarContrasena(usuario).expectStatus().isUnauthorized();
        cambiarContrasena(usuario).expectStatus().isUnauthorized();

        cambiarContrasena(usuario)
                .expectStatus()
                .isEqualTo(429)
                .expectHeader()
                .exists("Retry-After")
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("RATE_LIMITED");
        cambiarContrasena(UUID.randomUUID()).expectStatus().isUnauthorized();
    }

    private WebTestClient.ResponseSpec cambiarContrasena(UUID usuario) {
        String token = tokens.deUsuario(usuario, EnumSet.noneOf(Permission.class));
        return client.post()
                .uri("/auth/password")
                .headers(h -> h.setBearerAuth(token))
                .bodyValue(
                        Map.of("currentPassword", "Secreta2026xx", "newPassword", "OtraClave2026x"))
                .exchange();
    }

    @Test
    void laTerceraBusquedaDeLugaresDelMismoUsuarioDa429() {
        UUID usuario = UUID.randomUUID();
        buscarLugares(usuario).expectStatus().isOk();
        buscarLugares(usuario).expectStatus().isOk();

        buscarLugares(usuario)
                .expectStatus()
                .isEqualTo(429)
                .expectHeader()
                .exists("Retry-After")
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("RATE_LIMITED");
        buscarLugares(UUID.randomUUID()).expectStatus().isOk();
    }

    private WebTestClient.ResponseSpec buscarLugares(UUID usuario) {
        String token = tokens.deUsuario(usuario, EnumSet.of(Permission.GESTIONAR_GEOCERCAS));
        return client.get()
                .uri("/places?q=carolina")
                .headers(h -> h.setBearerAuth(token))
                .exchange();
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
