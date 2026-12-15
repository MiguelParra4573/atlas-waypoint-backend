package com.promethea.atlas.waypoint.security.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Lo que la cadena de filtros hace fuera de la matriz de permisos. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class SecurityConfigTests {

    private static final String FRONTEND = "http://localhost:15373";

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;

    private WebTestClient sinToken;

    @BeforeEach
    void quitarElTokenPorDefecto() {
        sinToken = sinToken(client);
    }

    @Test
    void elTokenVencidoOManipuladoDa401SinDetalle() {
        String vencido = rechazado(tokens.vencido());
        String manipulado = rechazado(tokens.conTodos() + "x");

        assertThat(vencido).isEqualTo(manipulado);
    }

    @Test
    void unaRutaSinReglaDevuelve403() {
        client.get().uri("/no-existe").exchange().expectStatus().isForbidden();
    }

    @Test
    void healthYLaDocumentacionSonPublicos() {
        sinToken.get().uri("/actuator/health").exchange().expectStatus().isOk();
        sinToken.get().uri("/actuator/health/liveness").exchange().expectStatus().isOk();
        sinToken.get().uri("/v3/api-docs").exchange().expectStatus().isOk();
    }

    @Test
    void actuatorSoloDesdeLaRedInterna() {
        sinToken.get().uri("/actuator/info").exchange().expectStatus().isOk();
    }

    @Test
    void corsSoloAceptaAlFrontend() {
        client.options()
                .uri("/vehicles")
                .header(HttpHeaders.ORIGIN, FRONTEND)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND)
                .expectHeader()
                .valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");

        client.options()
                .uri("/vehicles")
                .header(HttpHeaders.ORIGIN, "http://otro-sitio.com")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange()
                .expectStatus()
                .isForbidden();
    }

    /** Con una red interna que no incluye 127.0.0.1, la prueba llama desde fuera. */
    @Nested
    @TestPropertySource(properties = "waypoint.security.internal-networks=10.9.9.9/32")
    class DesdeFueraDeLaRedInterna {

        @Autowired WebTestClient otro;

        @Test
        void actuatorPideToken() {
            sinToken(otro).get().uri("/actuator/info").exchange().expectStatus().isUnauthorized();
            sinToken(otro).get().uri("/actuator/health").exchange().expectStatus().isOk();
        }
    }

    /** Devuelve el cuerpo del 401 después de comprobar su tipo y su cabecera. */
    private String rechazado(String token) {
        return String.valueOf(
                client.get()
                        .uri("/users")
                        .headers(cabeceras -> cabeceras.setBearerAuth(token))
                        .exchange()
                        .expectStatus()
                        .isUnauthorized()
                        .expectHeader()
                        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .expectHeader()
                        .valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                        .expectBody(String.class)
                        .returnResult()
                        .getResponseBody());
    }

    private static WebTestClient sinToken(WebTestClient cliente) {
        return cliente.mutate()
                .defaultHeaders(cabeceras -> cabeceras.remove(HttpHeaders.AUTHORIZATION))
                .build();
    }
}
