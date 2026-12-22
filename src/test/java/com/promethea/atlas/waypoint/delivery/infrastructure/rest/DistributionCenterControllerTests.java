package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.util.Map;
import java.util.Objects;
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
class DistributionCenterControllerTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void altaEnQuitoDevuelve201() {
        var cuerpo =
                crear("Quito norte", -0.18, -78.47)
                        .expectStatus()
                        .isCreated()
                        .expectBody(DistributionCenterResponse.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(Objects.requireNonNull(cuerpo).active()).isTrue();
        assertThat(cuerpo.name()).isEqualTo("Quito norte");
        assertThat(cuerpo.address()).isEqualTo("Av. Principal");
    }

    @Test
    void latitudFueraDeEcuadorDevuelve422PorCampo() {
        crear("Bogotá", 4.6, -78.47)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("lat");
    }

    @Test
    void nombreEnBlancoYDireccionLargaDevuelven422() {
        client.post()
                .uri("/distribution-centers")
                .bodyValue(
                        Map.of(
                                "name",
                                "   ",
                                "lat",
                                -0.18,
                                "lon",
                                -78.47,
                                "address",
                                "x".repeat(201)))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors.length()")
                .isEqualTo(2);
    }

    @Test
    void nombreRepetidoDevuelve422ConCampoName() {
        crear("Quito norte", -0.18, -78.47).expectStatus().isCreated();

        crear("Quito norte", -0.2, -78.5)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("name");
    }

    @Test
    void editarCambiaLosDatosYConservaElNombreDeSiMismo() {
        var creado = id(crear("Quito norte", -0.18, -78.47));

        client.put()
                .uri("/distribution-centers/{id}", creado)
                .bodyValue(Map.of("name", "Quito norte", "lat", -0.25, "lon", -78.5))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.lat")
                .isEqualTo(-0.25)
                .jsonPath("$.address")
                .isEmpty();
    }

    @Test
    void bajaYReactivacionPasanPorPatchYElListadoFiltra() {
        var creado = id(crear("Quito norte", -0.18, -78.47));

        patch(creado, false)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);
        patch(creado, false).expectStatus().isOk();

        client.get()
                .uri("/distribution-centers")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(0);
        client.get()
                .uri("/distribution-centers?active=all")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(1);

        patch(creado, true).expectStatus().isOk().expectBody().jsonPath("$.active").isEqualTo(true);
    }

    @Test
    void patchSinActiveDevuelve422() {
        var creado = id(crear("Quito norte", -0.18, -78.47));

        client.patch()
                .uri("/distribution-centers/{id}", creado)
                .bodyValue(Map.of())
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void centroInexistenteDevuelve404() {
        client.put()
                .uri("/distribution-centers/{id}", java.util.UUID.randomUUID())
                .bodyValue(Map.of("name", "X", "lat", -0.18, "lon", -78.47))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    private WebTestClient.ResponseSpec crear(String nombre, double lat, double lon) {
        return client.post()
                .uri("/distribution-centers")
                .bodyValue(
                        Map.of("name", nombre, "lat", lat, "lon", lon, "address", "Av. Principal"))
                .exchange();
    }

    private WebTestClient.ResponseSpec patch(java.util.UUID id, boolean activo) {
        return client.patch()
                .uri("/distribution-centers/{id}", id)
                .bodyValue(Map.of("active", activo))
                .exchange();
    }

    private static java.util.UUID id(WebTestClient.ResponseSpec respuesta) {
        return Objects.requireNonNull(
                        respuesta
                                .expectBody(DistributionCenterResponse.class)
                                .returnResult()
                                .getResponseBody())
                .id();
    }
}
