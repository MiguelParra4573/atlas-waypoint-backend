package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.DeliveryRepository;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.LocationRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class LocationControllerTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired LocationRepository puntos;
    @Autowired DeliveryRepository entregas;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void altaDevuelve201ConRadioPorDefecto() {
        var resultado =
                client.post()
                        .uri("/locations")
                        .bodyValue(Map.of("name", "Bodega norte", "lat", -0.18, "lon", -78.47))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(LocationResponse.class)
                        .returnResult();

        LocationResponse cuerpo = Objects.requireNonNull(resultado.getResponseBody());

        assertThat(cuerpo.id()).isNotNull();
        assertThat(cuerpo.radiusM()).isEqualTo(100);
        assertThat(cuerpo.active()).isTrue();
        assertThat(resultado.getResponseHeaders().getLocation())
                .hasToString("/locations/" + cuerpo.id());
    }

    @Test
    void radioCeroDevuelve422SinFila() {
        client.post()
                .uri("/locations")
                .bodyValue(
                        Map.of("name", "Bodega norte", "lat", -0.18, "lon", -78.47, "radiusM", 0))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        campos -> assertThat(campos).containsExactly("radiusM"));

        assertThat(puntos.count().block()).isZero();
    }

    @Test
    void borrarPuntoConEntregasDevuelve409() {
        Location origen = guardado("Bodega norte");
        Location destino = guardado("Cliente sur");
        OffsetDateTime ahora = OffsetDateTime.now(ZoneOffset.UTC);
        entregas.save(Delivery.nueva(origen.id(), destino.id(), ahora, ahora.plusHours(2))).block();

        client.delete()
                .uri("/locations/{id}", destino.id())
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);

        StepVerifier.create(puntos.findById(Objects.requireNonNull(destino.id())))
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    void borrarPuntoLibreDevuelve204() {
        UUID id = Objects.requireNonNull(guardado("Punto libre").id());

        client.delete().uri("/locations/{id}", id).exchange().expectStatus().isNoContent();

        StepVerifier.create(puntos.findById(id)).verifyComplete();
    }

    @Test
    void desactivadoNoApareceEnElListado() {
        guardado("Activo");
        UUID desactivado = Objects.requireNonNull(guardado("Desactivado").id());

        client.post()
                .uri("/locations/{id}/deactivate", desactivado)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);

        client.get()
                .uri("/locations")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items.length()")
                .isEqualTo(1)
                .jsonPath("$.items[0].name")
                .isEqualTo("Activo")
                .jsonPath("$.total")
                .isEqualTo(1);
    }

    @Test
    void listadoNuncaDevuelveMasDe200() {
        puntos.saveAll(Flux.range(0, 201).map(i -> punto("Punto " + i))).blockLast();

        client.get()
                .uri("/locations?size=500")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.size")
                .isEqualTo(200)
                .jsonPath("$.items.length()")
                .isEqualTo(200)
                .jsonPath("$.total")
                .isEqualTo(201);
    }

    @Test
    void coordenadasFueraDeEcuadorDan422ConElCampo() {
        for (Map<String, Object> malo :
                List.of(
                        Map.<String, Object>of("name", "A", "lat", 4.75, "lon", -78.47),
                        Map.<String, Object>of("name", "A", "lat", -0.18, "lon", -74.05),
                        Map.<String, Object>of("name", "A", "lat", -5.5, "lon", -78.47))) {
            client.post()
                    .uri("/locations")
                    .bodyValue(malo)
                    .exchange()
                    .expectStatus()
                    .isEqualTo(422)
                    .expectBody(String.class)
                    .value(c -> assertThat(c).containsPattern("\"field\":\"(lat|lon)\""));
        }
        assertThat(puntos.count().block()).isZero();
    }

    @Test
    void radioFueraDe10A5000Da422() {
        for (int radio : new int[] {9, 5001}) {
            client.post()
                    .uri("/locations")
                    .bodyValue(Map.of("name", "A", "lat", -0.18, "lon", -78.47, "radiusM", radio))
                    .exchange()
                    .expectStatus()
                    .isEqualTo(422)
                    .expectBody(String.class)
                    .value(c -> assertThat(c).contains("\"field\":\"radiusM\""));
        }
    }

    @Test
    void elFiltroActiveListaActivosInactivosOTodos() {
        guardado("Activo");
        UUID baja = Objects.requireNonNull(guardado("Baja").id());
        client.post().uri("/locations/{id}/deactivate", baja).exchange().expectStatus().isOk();

        assertThat(totalDe("")).isEqualTo(1);
        assertThat(totalDe("?active=true")).isEqualTo(1);
        assertThat(totalDe("?active=false")).isEqualTo(1);
        assertThat(totalDe("?active=all")).isEqualTo(2);
        client.get()
                .uri("/locations?active=quizas")
                .exchange()
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("active");
    }

    private int totalDe(String consulta) {
        return Objects.requireNonNull(
                        client.get()
                                .uri("/locations" + consulta)
                                .exchange()
                                .expectStatus()
                                .isOk()
                                .expectBody(LocationPageResponse.class)
                                .returnResult()
                                .getResponseBody())
                .items()
                .size();
    }

    private Location guardado(String nombre) {
        return Objects.requireNonNull(puntos.save(punto(nombre)).block());
    }

    private static Location punto(String nombre) {
        return Location.nueva(
                nombre, new BigDecimal("4.750000"), new BigDecimal("-74.050000"), 100);
    }
}
