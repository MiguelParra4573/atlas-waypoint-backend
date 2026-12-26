package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.common.validacion.CedulasDePrueba;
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
                        .bodyValue(new DriverRequest("Ana Gómez", CedulasDePrueba.UNO))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(DriverResponse.class)
                        .returnResult();

        DriverResponse cuerpo = resultado.getResponseBody();
        URI location = resultado.getResponseHeaders().getLocation();

        assertThat(cuerpo.id()).isNotNull();
        assertThat(cuerpo.fullName()).isEqualTo("Ana Gómez");
        assertThat(cuerpo.document()).isEqualTo(CedulasDePrueba.UNO);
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
                .bodyValue(new DriverRequest("Ana Gómez", CedulasDePrueba.UNO))
                .exchange()
                .expectStatus()
                .isCreated();

        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("Otra Persona", CedulasDePrueba.UNO))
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
    void nombreConNumerosDevuelve422EnFullName() {
        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("Juan2", null))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        campos -> assertThat(campos).containsExactly("fullName"));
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
        UUID id = crear("Ana Gómez", CedulasDePrueba.UNO);

        client.put()
                .uri("/drivers/{id}", id)
                .bodyValue(new DriverRequest("Ana María Gómez", CedulasDePrueba.DOS))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(id.toString())
                .jsonPath("$.fullName")
                .isEqualTo("Ana María Gómez")
                .jsonPath("$.document")
                .isEqualTo(CedulasDePrueba.DOS)
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @Test
    void editarConSuPropioDocumentoEsValido() {
        UUID id = crear("Ana Gómez", CedulasDePrueba.UNO);

        client.put()
                .uri("/drivers/{id}", id)
                .bodyValue(new DriverRequest("Ana M. Gómez", CedulasDePrueba.UNO))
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
        crear("Ana Gómez", CedulasDePrueba.UNO);
        UUID luis = crear("Luis Pérez", CedulasDePrueba.DOS);

        client.put()
                .uri("/drivers/{id}", luis)
                .bodyValue(new DriverRequest("Luis Pérez", CedulasDePrueba.UNO))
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

    @Test
    void cedulaConVerificadorInvalidoDevuelve422ConElCampoDocument() {
        String mala = CedulasDePrueba.UNO.substring(0, 9) + "0";
        if (mala.equals(CedulasDePrueba.UNO)) {
            mala = CedulasDePrueba.UNO.substring(0, 9) + "1";
        }

        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("Ana Gómez", mala))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("document")
                .jsonPath("$.errors[0].message")
                .value(mensaje -> assertThat((String) mensaje).contains("Cédula"));

        assertThat(conductores.count().block()).isZero();
    }

    @Test
    void documentoLibreComoCC1001SeRechaza() {
        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("Ana Gómez", "CC-1001"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void laCedulaSeGuardaSinGuionesYUnBlancoEsSinDocumento() {
        String conGuion =
                CedulasDePrueba.UNO.substring(0, 9) + "-" + CedulasDePrueba.UNO.substring(9);

        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("Ana Gómez", conGuion))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.document")
                .isEqualTo(CedulasDePrueba.UNO);

        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("Luis Pérez", "   "))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.document")
                .doesNotExist();
    }

    @Test
    void nombreDeSoloEspaciosOMasDe120SeRechaza() {
        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("     ", null))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        client.post()
                .uri("/drivers")
                .bodyValue(new DriverRequest("N".repeat(121), null))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void laRespuestaTraeElVehiculoAsignadoONulo() {
        UUID ana = crear("Ana", null);
        UUID luis = crear("Luis", null);
        UUID vehiculo = vehiculos.save(VehicleRows.nueva("GAA-4321", "TRUCK", 1000)).block().id();
        client.put()
                .uri("/drivers/{id}/vehicle", ana)
                .bodyValue(new AssignmentRequest(vehiculo, null))
                .exchange()
                .expectStatus()
                .isOk();

        client.get()
                .uri("/drivers")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items[?(@.fullName=='Ana')].vehicleId")
                .isEqualTo(vehiculo.toString())
                .jsonPath("$.items[?(@.fullName=='Ana')].plate")
                .isEqualTo("GAA-4321")
                .jsonPath("$.items[?(@.fullName=='Luis')].plate")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        placas -> assertThat(placas).containsOnlyNulls());

        client.put()
                .uri("/drivers/{id}", ana)
                .bodyValue(new DriverRequest("Ana M.", null))
                .exchange()
                .expectBody()
                .jsonPath("$.plate")
                .isEqualTo("GAA-4321");
        client.put()
                .uri("/drivers/{id}", luis)
                .bodyValue(new DriverRequest("Luis P.", null))
                .exchange()
                .expectBody()
                .jsonPath("$.plate")
                .doesNotExist();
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
