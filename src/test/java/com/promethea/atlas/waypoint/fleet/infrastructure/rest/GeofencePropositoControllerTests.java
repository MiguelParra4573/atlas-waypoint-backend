package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.reactive.server.WebTestClient;

/** El propósito de una geocerca: alta, edición y filtro. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class GeofencePropositoControllerTests {

    /** Un cuadrado alrededor de (-0.18, -78.48). */
    private static final List<Map<String, Double>> CUADRADO =
            List.of(
                    vertice(-0.19, -78.49),
                    vertice(-0.19, -78.47),
                    vertice(-0.17, -78.47),
                    vertice(-0.17, -78.49));

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
    }

    private static Map<String, Double> vertice(double lat, double lon) {
        return Map.of("lat", lat, "lon", lon);
    }

    private static Map<String, Object> cuerpo(String nombre, @Nullable String proposito) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("name", nombre);
        cuerpo.put("polygon", CUADRADO);
        if (proposito != null) {
            cuerpo.put("purpose", proposito);
        }
        return cuerpo;
    }

    private GeofenceResponse crear(String nombre, @Nullable String proposito) {
        return Objects.requireNonNull(
                client.post()
                        .uri("/geofences")
                        .bodyValue(cuerpo(nombre, proposito))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(GeofenceResponse.class)
                        .returnResult()
                        .getResponseBody());
    }

    private GeofenceResponse editar(UUID id, @Nullable String proposito) {
        return Objects.requireNonNull(
                client.put()
                        .uri("/geofences/{id}", id)
                        .bodyValue(cuerpo("Norte", proposito))
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(GeofenceResponse.class)
                        .returnResult()
                        .getResponseBody());
    }

    private GeofencePageResponse listar(String consulta) {
        return Objects.requireNonNull(
                client.get()
                        .uri("/geofences" + consulta)
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(GeofencePageResponse.class)
                        .returnResult()
                        .getResponseBody());
    }

    @Test
    void sinPropositoElAltaQuedaEnOtherYLaEdicionConservaElQueHabia() {
        assertThat(crear("Sin decir", null).purpose()).isEqualTo("OTHER");

        GeofenceResponse norte = crear("Norte", "DELIVERY");
        assertThat(norte.purpose()).isEqualTo("DELIVERY");

        assertThat(editar(norte.id(), null).purpose()).isEqualTo("DELIVERY");
        assertThat(editar(norte.id(), "RISK").purpose()).isEqualTo("RISK");
        assertThat(listar("?purpose=RISK").items())
                .extracting(GeofenceResponse::name)
                .containsExactly("Norte");
    }

    @ParameterizedTest
    @ValueSource(strings = {"delivery", "PARKING", ""})
    void unPropositoDesconocidoDa422(String proposito) {
        client.post()
                .uri("/geofences")
                .bodyValue(cuerpo("Norte", proposito))
                .exchange()
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("purpose");
    }

    @Test
    void elListadoFiltraPorPropositoYCuentaSoloLosFiltrados() {
        crear("B reparto", "DELIVERY");
        crear("A reparto", "DELIVERY");
        crear("Patio", "DEPOT");

        GeofencePageResponse reparto = listar("?purpose=DELIVERY&size=1");

        assertThat(reparto.total()).isEqualTo(2);
        assertThat(reparto.items()).extracting(GeofenceResponse::name).containsExactly("A reparto");
        assertThat(listar("?purpose=depot").total()).isEqualTo(1);
        assertThat(listar("?purpose=all").total()).isEqualTo(3);
        assertThat(listar("").total()).isEqualTo(3);
        client.get()
                .uri("/geofences?purpose=PARKING")
                .exchange()
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("purpose");
    }
}
