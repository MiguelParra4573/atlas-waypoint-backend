package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.GeofenceRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleGeofenceRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import reactor.core.publisher.Flux;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class GeofenceControllerTests {

    private static final List<Map<String, Double>> TRIANGULO =
            List.of(vertice(-0.2, -78.5), vertice(-0.2, -78.4), vertice(-0.1, -78.4));

    private static final String POLIGONO_JSON =
            "[{\"lat\":0.0,\"lon\":0.0},{\"lat\":0.0,\"lon\":10.0},{\"lat\":10.0,\"lon\":10.0}]";

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired GeofenceRepository geocercas;
    @Autowired VehicleGeofenceRepository asignaciones;
    @Autowired VehicleRepository vehiculos;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void altaDevuelve201ConLocationYNaceActiva() {
        var resultado =
                client.post()
                        .uri("/geofences")
                        .bodyValue(alta("Centro", TRIANGULO, 50, null))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(GeofenceResponse.class)
                        .returnResult();

        GeofenceResponse cuerpo = Objects.requireNonNull(resultado.getResponseBody());
        URI location = resultado.getResponseHeaders().getLocation();

        assertThat(cuerpo.id()).isNotNull();
        assertThat(cuerpo.name()).isEqualTo("Centro");
        assertThat(cuerpo.active()).isTrue();
        assertThat(cuerpo.fleetWide()).isFalse();
        assertThat(cuerpo.speedLimitKmh()).isEqualTo(50);
        assertThat(cuerpo.polygon())
                .containsExactly(
                        new VertexDto(-0.2, -78.5),
                        new VertexDto(-0.2, -78.4),
                        new VertexDto(-0.1, -78.4));
        assertThat(location).hasToString("/geofences/" + cuerpo.id());
    }

    @Test
    void poligonoDeDosVerticesDevuelve422SinFila() {
        client.post()
                .uri("/geofences")
                .bodyValue(
                        alta(
                                "Centro",
                                List.of(vertice(-0.2, -78.5), vertice(-0.2, -78.4)),
                                null,
                                null))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("polygon");

        assertThat(geocercas.count().block()).isZero();
    }

    @Test
    void nombreRepetidoDevuelve422() {
        crear("Centro");

        client.post()
                .uri("/geofences")
                .bodyValue(alta("Centro", TRIANGULO, null, null))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("name");

        assertThat(geocercas.count().block()).isEqualTo(1);
    }

    @Test
    void asignarDosVecesDejaUnaSolaFila() {
        UUID geocercaId = crear("Centro");
        UUID vehiculoId = vehiculo("GEO001");

        for (int i = 0; i < 2; i++) {
            client.put()
                    .uri("/vehicles/{v}/geofences/{g}", vehiculoId, geocercaId)
                    .exchange()
                    .expectStatus()
                    .isOk();
        }

        assertThat(asignaciones.findVehicleIdsByGeofenceId(geocercaId).collectList().block())
                .containsExactly(vehiculoId);
    }

    @Test
    void asignarAVehiculoInexistenteDevuelve404() {
        UUID geocercaId = crear("Centro");

        client.put()
                .uri("/vehicles/{v}/geofences/{g}", UUID.randomUUID(), geocercaId)
                .exchange()
                .expectStatus()
                .isNotFound();

        assertThat(asignaciones.findVehicleIdsByGeofenceId(geocercaId).collectList().block())
                .isEmpty();
    }

    @Test
    void desactivarLaSacaDeLasActivasSinBorrarAsignaciones() {
        UUID geocercaId = crear("Centro");
        UUID vehiculoId = vehiculo("GEO001");
        client.put()
                .uri("/vehicles/{v}/geofences/{g}", vehiculoId, geocercaId)
                .exchange()
                .expectStatus()
                .isOk();

        client.post()
                .uri("/geofences/{id}/deactivate", geocercaId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);

        assertThat(geocercas.findByActiveTrue().collectList().block()).isEmpty();
        assertThat(asignaciones.findVehicleIdsByGeofenceId(geocercaId).collectList().block())
                .containsExactly(vehiculoId);
    }

    @Test
    void editarCambiaElPoligonoYElLimite() {
        UUID geocercaId = crear("Centro");
        List<Map<String, Double>> cuadrado =
                List.of(
                        vertice(-0.2, -78.5),
                        vertice(-0.2, -78.0),
                        vertice(0.3, -78.0),
                        vertice(0.3, -78.5));

        client.put()
                .uri("/geofences/{id}", geocercaId)
                .bodyValue(Map.of("polygon", cuadrado, "speedLimitKmh", 30))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Centro")
                .jsonPath("$.speedLimitKmh")
                .isEqualTo(30)
                .jsonPath("$.polygon.length()")
                .isEqualTo(4);

        Geofence guardada = Objects.requireNonNull(geocercas.findById(geocercaId).block());
        assertThat(guardada.speedLimitKmh()).isEqualTo(30);
        assertThat(guardada.polygon()).contains("0.3");
    }

    @Test
    void listadoNuncaDevuelveMasDe200() {
        geocercas
                .saveAll(
                        Flux.range(0, 201)
                                .map(i -> Geofence.nueva("Zona " + i, POLIGONO_JSON, null)))
                .blockLast();

        client.get()
                .uri("/geofences?size=500")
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
    void geocercaGlobalSeGuardaConFleetWide() {
        GeofenceResponse cuerpo =
                client.post()
                        .uri("/geofences")
                        .bodyValue(alta("Toda la flota", TRIANGULO, null, true))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(GeofenceResponse.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(Objects.requireNonNull(cuerpo).fleetWide()).isTrue();
        Geofence guardada = Objects.requireNonNull(geocercas.findById(cuerpo.id()).block());
        assertThat(guardada.fleetWide()).isTrue();
    }

    @Test
    void verticeFueraDeEcuadorDevuelve422ConElCampoDelVertice() {
        var bogota = List.of(vertice(4.6, -78.5), vertice(-0.2, -78.4), vertice(-0.1, -78.4));

        client.post()
                .uri("/geofences")
                .bodyValue(alta("Bogotá", bogota, null, null))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("polygon[0].lat");

        assertThat(geocercas.count().block()).isZero();
    }

    @Test
    void poligonoEnMonoDevuelve422ConElCampoPolygon() {
        var mono =
                List.of(
                        vertice(-0.2, -78.5),
                        vertice(-0.1, -78.4),
                        vertice(-0.1, -78.5),
                        vertice(-0.2, -78.4));

        client.post()
                .uri("/geofences")
                .bodyValue(alta("Moño", mono, null, null))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("polygon");

        assertThat(geocercas.count().block()).isZero();
    }

    @Test
    void limiteDeVelocidadFueraDe5A200Devuelve422() {
        for (int limite : new int[] {4, 201}) {
            client.post()
                    .uri("/geofences")
                    .bodyValue(alta("Zona " + limite, TRIANGULO, limite, null))
                    .exchange()
                    .expectStatus()
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                    .expectBody()
                    .jsonPath("$.errors[0].field")
                    .isEqualTo("speedLimitKmh");
        }
    }

    @Test
    void nombreEnBlancoOMuyLargoDevuelve422() {
        for (String nombre : new String[] {"   ", "N".repeat(101)}) {
            client.post()
                    .uri("/geofences")
                    .bodyValue(alta(nombre, TRIANGULO, null, null))
                    .exchange()
                    .expectStatus()
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                    .expectBody()
                    .jsonPath("$.errors[0].field")
                    .isEqualTo("name");
        }
    }

    @Test
    void editarPuedeCambiarNombreYAlcance() {
        UUID geocercaId = crear("Centro");

        client.put()
                .uri("/geofences/{id}", geocercaId)
                .bodyValue(
                        Map.of("name", "Centro histórico", "polygon", TRIANGULO, "fleetWide", true))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Centro histórico")
                .jsonPath("$.fleetWide")
                .isEqualTo(true);

        Geofence guardada = Objects.requireNonNull(geocercas.findById(geocercaId).block());
        assertThat(guardada.name()).isEqualTo("Centro histórico");
        assertThat(guardada.fleetWide()).isTrue();
    }

    @Test
    void editarConElNombreDeOtraGeocercaDevuelve422() {
        UUID geocercaId = crear("Centro");
        crear("Norte");

        client.put()
                .uri("/geofences/{id}", geocercaId)
                .bodyValue(Map.of("name", "Norte", "polygon", TRIANGULO))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("name");

        assertThat(Objects.requireNonNull(geocercas.findById(geocercaId).block()).name())
                .isEqualTo("Centro");
    }

    @Test
    void editarConPoligonoFueraDeEcuadorDevuelve422() {
        UUID geocercaId = crear("Centro");

        client.put()
                .uri("/geofences/{id}", geocercaId)
                .bodyValue(
                        Map.of(
                                "polygon",
                                List.of(
                                        vertice(4.6, -74.0),
                                        vertice(4.7, -74.0),
                                        vertice(4.7, -74.1))))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void reactivarVuelveAHabilitarYEsIdempotente() {
        UUID geocercaId = crear("Centro");
        client.post()
                .uri("/geofences/{id}/deactivate", geocercaId)
                .exchange()
                .expectStatus()
                .isOk();

        for (int i = 0; i < 2; i++) {
            client.post()
                    .uri("/geofences/{id}/reactivate", geocercaId)
                    .exchange()
                    .expectStatus()
                    .isOk()
                    .expectBody()
                    .jsonPath("$.active")
                    .isEqualTo(true);
        }

        assertThat(geocercas.findByActiveTrue().collectList().block()).hasSize(1);
    }

    @Test
    void reactivarUnaGeocercaInexistenteDevuelve404() {
        client.post()
                .uri("/geofences/{id}/reactivate", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void desasignarQuitaLaFilaYEsIdempotente() {
        UUID geocercaId = crear("Centro");
        UUID vehiculoId = vehiculo("GEO-001");
        client.put()
                .uri("/vehicles/{v}/geofences/{g}", vehiculoId, geocercaId)
                .exchange()
                .expectStatus()
                .isOk();

        for (int i = 0; i < 2; i++) {
            client.delete()
                    .uri("/vehicles/{v}/geofences/{g}", vehiculoId, geocercaId)
                    .exchange()
                    .expectStatus()
                    .isNoContent();
        }

        assertThat(asignaciones.findVehicleIdsByGeofenceId(geocercaId).collectList().block())
                .isEmpty();
    }

    @Test
    void desasignarConVehiculoOGeocercaInexistentesDevuelve404() {
        UUID geocercaId = crear("Centro");
        UUID vehiculoId = vehiculo("GEO-001");

        client.delete()
                .uri("/vehicles/{v}/geofences/{g}", UUID.randomUUID(), geocercaId)
                .exchange()
                .expectStatus()
                .isNotFound();
        client.delete()
                .uri("/vehicles/{v}/geofences/{g}", vehiculoId, UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void listaLosVehiculosAsignadosPorPlacaYPaginados() {
        UUID geocercaId = crear("Centro");
        UUID b = vehiculo("BAA-002");
        UUID a = vehiculo("AAA-001");
        vehiculo("CAA-003");
        for (UUID v : List.of(a, b)) {
            client.put()
                    .uri("/vehicles/{v}/geofences/{g}", v, geocercaId)
                    .exchange()
                    .expectStatus()
                    .isOk();
        }

        client.get()
                .uri("/geofences/{id}/vehicles", geocercaId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(2)
                .jsonPath("$.items[0].plate")
                .isEqualTo("AAA-001")
                .jsonPath("$.items[1].plate")
                .isEqualTo("BAA-002");

        client.get()
                .uri("/geofences/{id}/vehicles?size=1&page=1", geocercaId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items.length()")
                .isEqualTo(1)
                .jsonPath("$.items[0].plate")
                .isEqualTo("BAA-002")
                .jsonPath("$.total")
                .isEqualTo(2);
    }

    @Test
    void listarVehiculosDeUnaGeocercaInexistenteDevuelve404() {
        client.get()
                .uri("/geofences/{id}/vehicles", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    private UUID crear(String nombre) {
        GeofenceResponse cuerpo =
                client.post()
                        .uri("/geofences")
                        .bodyValue(alta(nombre, TRIANGULO, null, null))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(GeofenceResponse.class)
                        .returnResult()
                        .getResponseBody();
        return Objects.requireNonNull(cuerpo).id();
    }

    private UUID vehiculo(String placa) {
        VehicleRow fila = vehiculos.save(VehicleRows.nueva(placa, "TRUCK", 1000)).block();
        return Objects.requireNonNull(Objects.requireNonNull(fila).id());
    }

    /** Cuerpo JSON de alta; los campos nulos se omiten para probar sus valores por defecto. */
    private static Map<String, Object> alta(
            String nombre,
            List<Map<String, Double>> poligono,
            @Nullable Integer limite,
            @Nullable Boolean global) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("name", nombre);
        cuerpo.put("polygon", poligono);
        if (limite != null) {
            cuerpo.put("speedLimitKmh", limite);
        }
        if (global != null) {
            cuerpo.put("fleetWide", global);
        }
        return cuerpo;
    }

    private static Map<String, Double> vertice(double lat, double lon) {
        return Map.of("lat", lat, "lon", lon);
    }
}
