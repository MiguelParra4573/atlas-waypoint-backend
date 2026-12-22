package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class DeliveryWindowTemplateControllerTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void altaDevuelve201ConHorasHHmm() {
        var cuerpo =
                crear("Mañana", "08:00", "12:00")
                        .expectStatus()
                        .isCreated()
                        .expectBody(DeliveryWindowTemplateResponse.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(Objects.requireNonNull(cuerpo).startTime()).isEqualTo("08:00");
        assertThat(cuerpo.endTime()).isEqualTo("12:00");
        assertThat(cuerpo.active()).isTrue();
    }

    @Test
    void finAnteriorAlInicioDevuelve422ConCampoEndTime() {
        crear("Mala", "12:00", "08:00")
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("endTime");
    }

    @Test
    void formatoDeHoraInvalidoDevuelve422PorCampo() {
        crear("Rara", "25:00", "12:00")
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("startTime");
    }

    @Test
    void nombreRepetidoDevuelve422() {
        crear("Mañana", "08:00", "12:00").expectStatus().isCreated();

        crear("Mañana", "09:00", "13:00")
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("name");
    }

    @Test
    void editarYDarDeBaja() {
        UUID id = id(crear("Mañana", "08:00", "12:00"));

        client.put()
                .uri("/delivery-window-templates/{id}", id)
                .bodyValue(Map.of("name", "Mañana", "startTime", "07:30", "endTime", "11:00"))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.startTime")
                .isEqualTo("07:30");
        client.patch()
                .uri("/delivery-window-templates/{id}", id)
                .bodyValue(Map.of("active", false))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);
        client.get()
                .uri("/delivery-window-templates")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(0);
        client.get()
                .uri("/delivery-window-templates?active=all")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(1);
    }

    @Test
    void plantillaInexistenteDevuelve404() {
        client.patch()
                .uri("/delivery-window-templates/{id}", UUID.randomUUID())
                .bodyValue(Map.of("active", false))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    private WebTestClient.ResponseSpec crear(String nombre, String inicio, String fin) {
        return client.post()
                .uri("/delivery-window-templates")
                .bodyValue(Map.of("name", nombre, "startTime", inicio, "endTime", fin))
                .exchange();
    }

    private static UUID id(WebTestClient.ResponseSpec respuesta) {
        return Objects.requireNonNull(
                        respuesta
                                .expectBody(DeliveryWindowTemplateResponse.class)
                                .returnResult()
                                .getResponseBody())
                .id();
    }
}
