package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.DriverAssignmentRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.DriverRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class DriverAssignmentControllerTests {

    private static final OffsetDateTime AYER = OffsetDateTime.parse("2026-01-01T08:00:00Z");
    private static final OffsetDateTime HOY = OffsetDateTime.parse("2026-01-02T08:00:00Z");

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
    void asignarDevuelve200ConLaAsignacionVigente() {
        UUID conductor = conductor("Ana");
        UUID vehiculo = vehiculo("ABC123");

        AssignmentResponse cuerpo =
                asignar(conductor, vehiculo, null)
                        .expectStatus()
                        .isOk()
                        .expectBody(AssignmentResponse.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(cuerpo.id()).isNotNull();
        assertThat(cuerpo.driverId()).isEqualTo(conductor);
        assertThat(cuerpo.vehicleId()).isEqualTo(vehiculo);
        assertThat(cuerpo.startedAt()).isNotNull();
        assertThat(cuerpo.endedAt()).isNull();
    }

    @Test
    void asignarVehiculoOcupadoCierraLaAnteriorYDejaUnaVigente() {
        UUID ana = conductor("Ana");
        UUID luis = conductor("Luis");
        UUID vehiculo = vehiculo("ABC123");

        asignar(ana, vehiculo, AYER).expectStatus().isOk();
        asignar(luis, vehiculo, HOY).expectStatus().isOk();

        List<DriverAssignment> filas = todas();
        assertThat(filas).hasSize(2);
        assertThat(filas)
                .filteredOn(DriverAssignment::vigente)
                .singleElement()
                .extracting(DriverAssignment::driverId)
                .isEqualTo(luis);
        DriverAssignment deAna =
                filas.stream().filter(a -> a.driverId().equals(ana)).findFirst().orElseThrow();
        assertThat(deAna.vigente()).isFalse();
        assertThat(Objects.requireNonNull(deAna.endedAt()).isEqual(HOY)).isTrue();
    }

    @Test
    void liberarYReasignarDejaUnaVigentePorLado() {
        UUID ana = conductor("Ana");
        UUID luis = conductor("Luis");
        UUID primero = vehiculo("ABC123");
        UUID segundo = vehiculo("XYZ789");

        asignar(ana, primero, AYER).expectStatus().isOk();
        client.post()
                .uri("/drivers/{id}/release", ana)
                .bodyValue(new ReleaseRequest(HOY))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.endedAt")
                .exists();
        asignar(luis, primero, HOY.plusHours(1)).expectStatus().isOk();
        asignar(ana, segundo, HOY.plusHours(2)).expectStatus().isOk();

        List<DriverAssignment> filas = todas();
        List<DriverAssignment> vigentes = filas.stream().filter(DriverAssignment::vigente).toList();
        assertThat(filas).hasSize(3);
        assertThat(vigentes).hasSize(2);
        assertThat(vigentes)
                .extracting(DriverAssignment::vehicleId)
                .containsExactlyInAnyOrder(primero, segundo);
        assertThat(vigentes)
                .extracting(DriverAssignment::driverId)
                .containsExactlyInAnyOrder(ana, luis);
        assertThat(filas)
                .filteredOn(a -> !a.vigente())
                .singleElement()
                .satisfies(
                        cerrada -> {
                            assertThat(cerrada.driverId()).isEqualTo(ana);
                            assertThat(cerrada.vehicleId()).isEqualTo(primero);
                        });
    }

    @Test
    void asignarVehiculoRetiradoDevuelve422SinFilaNueva() {
        UUID conductor = conductor("Ana");
        UUID retirado =
                Objects.requireNonNull(
                                vehiculos
                                        .save(
                                                VehicleRows.conEstado(
                                                        VehicleRows.nueva("RET001", "TRUCK", 1000),
                                                        VehicleStatus.DECOMMISSIONED))
                                        .block())
                        .id();

        asignar(conductor, Objects.requireNonNull(retirado), null)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);

        assertThat(asignaciones.count().block()).isEqualTo(0);
    }

    @Test
    void asignarConductorInexistenteDevuelve404() {
        asignar(UUID.randomUUID(), vehiculo("ABC123"), null).expectStatus().isNotFound();

        assertThat(asignaciones.count().block()).isEqualTo(0);
    }

    @Test
    void liberarSinAsignacionVigenteDevuelve409() {
        UUID conductor = conductor("Ana");

        client.post()
                .uri("/drivers/{id}/release", conductor)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void liberarConFinAnteriorAlInicioDevuelve422() {
        UUID conductor = conductor("Ana");
        asignar(conductor, vehiculo("ABC123"), HOY).expectStatus().isOk();

        client.post()
                .uri("/drivers/{id}/release", conductor)
                .bodyValue(new ReleaseRequest(AYER))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("endedAt");

        assertThat(todas()).singleElement().matches(DriverAssignment::vigente);
    }

    @Test
    void consultaEnUnInstantePasadoDevuelveElConductorDeEntonces() {
        UUID ana = conductor("Ana");
        UUID luis = conductor("Luis");
        UUID vehiculo = vehiculo("ABC123");
        asignar(ana, vehiculo, AYER).expectStatus().isOk();
        asignar(luis, vehiculo, HOY).expectStatus().isOk();

        client.get()
                .uri(
                        b ->
                                b.path("/vehicles/{id}/driver")
                                        .queryParam("at", "2026-01-01T12:00:00Z")
                                        .build(vehiculo))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.driverId")
                .isEqualTo(ana.toString())
                .jsonPath("$.endedAt")
                .exists();

        client.get()
                .uri("/vehicles/{id}/driver", vehiculo)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.driverId")
                .isEqualTo(luis.toString());
    }

    @Test
    void vehiculoSinConductorDevuelve404() {
        client.get()
                .uri("/vehicles/{id}/driver", vehiculo("ABC123"))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    private UUID conductor(String nombre) {
        Driver guardado = conductores.save(Driver.nuevo(nombre, null)).block();
        return Objects.requireNonNull(Objects.requireNonNull(guardado).id());
    }

    private UUID vehiculo(String placa) {
        var guardado = vehiculos.save(VehicleRows.nueva(placa, "TRUCK", 1000)).block();
        return Objects.requireNonNull(Objects.requireNonNull(guardado).id());
    }

    private WebTestClient.ResponseSpec asignar(
            UUID conductor, UUID vehiculo, @Nullable OffsetDateTime inicio) {
        return client.put()
                .uri("/drivers/{id}/vehicle", conductor)
                .bodyValue(new AssignmentRequest(vehiculo, inicio))
                .exchange();
    }

    private List<DriverAssignment> todas() {
        return Objects.requireNonNull(asignaciones.findAll().collectList().block());
    }
}
