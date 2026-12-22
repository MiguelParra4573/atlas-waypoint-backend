package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.DriverAssignmentRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.DriverRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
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

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class DriverControllerTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DriverRepository conductores;
    @Autowired VehicleRepository vehiculos;
    @Autowired DriverAssignmentRepository asignaciones;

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

    @Test
    void editarDevuelve200ConLosDatosNuevos() {
        UUID id = crear("Ana Gómez", "CC-1001");

        client.put()
                .uri("/drivers/{id}", id)
                .bodyValue(new DriverRequest("Ana María Gómez", "CC-2002"))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(id.toString())
                .jsonPath("$.fullName")
                .isEqualTo("Ana María Gómez")
                .jsonPath("$.document")
                .isEqualTo("CC-2002")
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @Test
    void editarConSuPropioDocumentoEsValido() {
        UUID id = crear("Ana Gómez", "CC-1001");

        client.put()
                .uri("/drivers/{id}", id)
                .bodyValue(new DriverRequest("Ana M. Gómez", "CC-1001"))
                .exchange()
                .expectStatus()
                .isOk();
    }

    @Test
    void editarInexistenteDevuelve404() {
        client.put()
                .uri("/drivers/{id}", UUID.randomUUID())
                .bodyValue(new DriverRequest("Ana", null))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void editarConDocumentoDeOtroDevuelve422() {
        crear("Ana Gómez", "CC-1001");
        UUID luis = crear("Luis Pérez", "CC-2002");

        client.put()
                .uri("/drivers/{id}", luis)
                .bodyValue(new DriverRequest("Luis Pérez", "CC-1001"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("document");
    }

    @Test
    void desactivarYReactivar() {
        UUID id = crear("Ana Gómez", null);

        client.post()
                .uri("/drivers/{id}/deactivate", id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);
        assertThat(conductores.findById(id).block().active()).isFalse();

        client.post()
                .uri("/drivers/{id}/reactivate", id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @Test
    void desactivarLiberaLaAsignacionVigente() {
        UUID id = crear("Ana Gómez", null);
        UUID vehiculo = vehiculos.save(VehicleRows.nueva("ABC123", "TRUCK", 1000)).block().id();
        asignaciones
                .save(DriverAssignment.nueva(id, vehiculo, OffsetDateTime.now().minusDays(1)))
                .block();

        client.post().uri("/drivers/{id}/deactivate", id).exchange().expectStatus().isOk();

        assertThat(asignaciones.findByDriverIdAndEndedAtIsNull(id).block()).isNull();
        assertThat(asignaciones.count().block()).isEqualTo(1);
    }

    @Test
    void desactivarOReactivarInexistenteDevuelve404() {
        client.post()
                .uri("/drivers/{id}/deactivate", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
        client.post()
                .uri("/drivers/{id}/reactivate", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void asignarUnConductorInactivoDevuelve409() {
        UUID id = crear("Ana Gómez", null);
        UUID vehiculo = vehiculos.save(VehicleRows.nueva("ABC123", "TRUCK", 1000)).block().id();
        client.post().uri("/drivers/{id}/deactivate", id).exchange().expectStatus().isOk();

        client.put()
                .uri("/drivers/{id}/vehicle", id)
                .bodyValue(new AssignmentRequest(vehiculo, null))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void listadoFiltraPorActivo() {
        UUID ana = crear("Ana", null);
        crear("Luis", null);
        client.post().uri("/drivers/{id}/deactivate", ana).exchange().expectStatus().isOk();

        client.get()
                .uri("/drivers?active=false")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(1)
                .jsonPath("$.items[0].fullName")
                .isEqualTo("Ana");
        client.get()
                .uri("/drivers?active=true")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(1)
                .jsonPath("$.items[0].fullName")
                .isEqualTo("Luis");
        client.get().uri("/drivers").exchange().expectBody().jsonPath("$.total").isEqualTo(2);
    }

    private UUID crear(String nombre, String documento) {
        return client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest(nombre, documento))
                .exchange()
                .expectBody(DriverResponse.class)
                .returnResult()
                .getResponseBody()
                .id();
    }
}
