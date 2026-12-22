package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.DeliveryRepository;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.LocationRepository;
import java.math.BigDecimal;
import java.util.HashMap;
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

/** P20: crear entregas con centro de origen y plantilla de ventana. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class DeliveryOrigenYVentanaTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired LocationRepository puntos;
    @Autowired DeliveryRepository entregas;

    private UUID destino;
    private UUID centro;
    private UUID plantilla;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        destino =
                Objects.requireNonNull(
                        puntos.save(
                                        Location.nueva(
                                                "Cliente sur",
                                                new BigDecimal("-0.300000"),
                                                new BigDecimal("-78.500000"),
                                                100))
                                .block()
                                .id());
        centro =
                id(
                        "/distribution-centers",
                        Map.of("name", "Quito norte", "lat", -0.18, "lon", -78.47));
        plantilla =
                id(
                        "/delivery-window-templates",
                        Map.of("name", "Mañana", "startTime", "08:00", "endTime", "12:00"));
    }

    @Test
    void centroYPlantillaArmanOrigenYVentana() {
        var respuesta =
                alta(Map.of(
                                "originCenterId",
                                centro,
                                "windowTemplateId",
                                plantilla,
                                "date",
                                "2026-12-12"))
                        .expectStatus()
                        .isCreated()
                        .expectBody(DeliveryResponse.class)
                        .returnResult()
                        .getResponseBody();

        var entrega = Objects.requireNonNull(respuesta);
        assertThat(entrega.plannedStart().toInstant().toString()).isEqualTo("2026-12-12T13:00:00Z");
        assertThat(entrega.plannedEnd().toInstant().toString()).isEqualTo("2026-12-12T17:00:00Z");
        Location origen = puntos.findById(entrega.originLocationId()).block();
        assertThat(Objects.requireNonNull(origen).name()).isEqualTo("Quito norte");
        assertThat(origen.lat()).isEqualByComparingTo("-0.18");
    }

    @Test
    void dosEntregasDelMismoCentroReutilizanElPunto() {
        var cuerpo =
                Map.<String, Object>of(
                        "originCenterId",
                        centro,
                        "windowTemplateId",
                        plantilla,
                        "date",
                        "2026-12-12");

        alta(cuerpo).expectStatus().isCreated();
        alta(cuerpo).expectStatus().isCreated();

        assertThat(puntos.count().block()).isEqualTo(2L); // destino + un solo punto del centro
        assertThat(entregas.count().block()).isEqualTo(2L);
    }

    @Test
    void centroYPuntoDeOrigenAlaVezDevuelve422() {
        alta(Map.of(
                        "originCenterId",
                        centro,
                        "originLocationId",
                        destino,
                        "windowTemplateId",
                        plantilla,
                        "date",
                        "2026-12-12"))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("originCenterId");
    }

    @Test
    void plantillaMasHorasExplicitasDevuelve422() {
        alta(Map.of(
                        "originCenterId",
                        centro,
                        "windowTemplateId",
                        plantilla,
                        "date",
                        "2026-12-12",
                        "plannedStart",
                        "2026-12-12T13:00:00Z"))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("windowTemplateId");
    }

    @Test
    void plantillaSinFechaDevuelve422() {
        alta(Map.of("originCenterId", centro, "windowTemplateId", plantilla))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("date");
    }

    @Test
    void centroDadoDeBajaDevuelve422SinCrearEntrega() {
        client.patch()
                .uri("/distribution-centers/{id}", centro)
                .bodyValue(Map.of("active", false))
                .exchange()
                .expectStatus()
                .isOk();

        alta(Map.of("originCenterId", centro, "windowTemplateId", plantilla, "date", "2026-12-12"))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("originCenterId");
        assertThat(entregas.count().block()).isZero();
    }

    @Test
    void plantillaDadaDeBajaDevuelve422YLasEntregasPrevias() {
        var cuerpo =
                Map.<String, Object>of(
                        "originCenterId",
                        centro,
                        "windowTemplateId",
                        plantilla,
                        "date",
                        "2026-12-12");
        alta(cuerpo).expectStatus().isCreated();
        client.patch()
                .uri("/delivery-window-templates/{id}", plantilla)
                .bodyValue(Map.of("active", false))
                .exchange()
                .expectStatus()
                .isOk();

        alta(cuerpo)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("windowTemplateId");
        assertThat(entregas.count().block()).isEqualTo(1L);
    }

    @Test
    void elFormatoClasicoSigueVigente() {
        UUID origen =
                Objects.requireNonNull(
                        puntos.save(
                                        Location.nueva(
                                                "Bodega",
                                                new BigDecimal("-0.1"),
                                                new BigDecimal("-78.4"),
                                                100))
                                .block()
                                .id());

        alta(Map.of(
                        "originLocationId",
                        origen,
                        "plannedStart",
                        "2026-12-12T13:00:00Z",
                        "plannedEnd",
                        "2026-12-12T15:00:00Z"))
                .expectStatus()
                .isCreated();
    }

    private WebTestClient.ResponseSpec alta(Map<String, Object> extra) {
        Map<String, Object> cuerpo = new HashMap<>(extra);
        cuerpo.put("destinationLocationId", destino);
        cuerpo.put("cargoKg", 300);
        return client.post().uri("/deliveries").bodyValue(cuerpo).exchange();
    }

    private UUID id(String ruta, Map<String, Object> cuerpo) {
        var respuesta =
                client.post()
                        .uri(ruta)
                        .bodyValue(cuerpo)
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(Map.class)
                        .returnResult()
                        .getResponseBody();
        return UUID.fromString((String) Objects.requireNonNull(respuesta).get("id"));
    }
}
