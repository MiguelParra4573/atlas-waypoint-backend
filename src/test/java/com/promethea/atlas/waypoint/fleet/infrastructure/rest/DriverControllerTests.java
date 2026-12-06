package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.DriverRepository;
import java.net.URI;
import java.util.List;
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

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class DriverControllerTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DriverRepository conductores;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void altaDevuelve201ConLocation() {
        var resultado =
                client.post()
                        .uri("/drivers")
                        .bodyValue(new DriverRequest("Ana Gómez", "CC-1001"))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(DriverResponse.class)
                        .returnResult();

        DriverResponse cuerpo = resultado.getResponseBody();
        URI location = resultado.getResponseHeaders().getLocation();

        assertThat(cuerpo.id()).isNotNull();
        assertThat(cuerpo.fullName()).isEqualTo("Ana Gómez");
        assertThat(cuerpo.document()).isEqualTo("CC-1001");
        assertThat(cuerpo.createdAt()).isNotNull();
        assertThat(location).hasToString("/drivers/" + cuerpo.id());
    }

    @Test
    void altaSinDocumentoEsValida() {
        DriverResponse cuerpo =
                client.post()
                        .uri("/drivers")
                        .bodyValue(new DriverRequest("Luis Pérez", null))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(DriverResponse.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(cuerpo.id()).isNotNull();
        assertThat(cuerpo.document()).isNull();
    }

    @Test
    void altaConDocumentoRepetidoDevuelve422SinSegundoConductor() {
        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("Ana Gómez", "CC-1001"))
                .exchange()
                .expectStatus()
                .isCreated();

        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("Otra Persona", "CC-1001"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("document");

        assertThat(conductores.count().block()).isEqualTo(1);
    }

    @Test
    void altaConNombreVacioDevuelve422() {
        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("", null))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        campos -> assertThat(campos).containsExactly("fullName"));

        assertThat(conductores.count().block()).isEqualTo(0);
    }

    @Test
    void listadoNuncaDevuelveMasDe200() {
        conductores
                .saveAll(Flux.range(0, 201).map(i -> Driver.nuevo("Conductor " + i, null)))
                .blockLast();

        client.get()
                .uri("/drivers?size=500")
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
}
