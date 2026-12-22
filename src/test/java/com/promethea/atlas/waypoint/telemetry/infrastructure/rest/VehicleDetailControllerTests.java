package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.infrastructure.persistence.PositionRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Las tres rutas de P12 por HTTP, con Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class VehicleDetailControllerTests {

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired PositionRepository posiciones;

    UUID vehiculo;
    String token;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo =
                db.sql(
                                "INSERT INTO vehicle (plate, type, capacity_kg) VALUES"
                                        + " ('DET001','VAN',900) RETURNING id")
                        .map(f -> f.get(0, UUID.class))
                        .one()
                        .block();
        token = tokens.con(EnumSet.of(Permission.VER_OPERACION));
    }

    private void guardar(OffsetDateTime ts) {
        posiciones
                .save(
                        Position.deTelemetria(
                                vehiculo,
                                ts,
                                new BigDecimal("4.710000"),
                                new BigDecimal("-74.070000"),
                                new BigDecimal("30.0"),
                                (short) 90))
                .block();
    }

    private WebTestClient.ResponseSpec get(String ruta, String bearer) {
        return client.get().uri(ruta).headers(c -> c.setBearerAuth(bearer)).exchange();
    }

    @Test
    void elDetalleTraeLaUltimaPosicion() {
        OffsetDateTime ahora = OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(10);
        guardar(ahora.minusMinutes(5));
        guardar(ahora);

        VehicleDetailResponse cuerpo =
                get("/vehicles/" + vehiculo + "/detail", token)
                        .expectStatus()
                        .isOk()
                        .expectBody(VehicleDetailResponse.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(cuerpo.plate()).isEqualTo("DET001");
        assertThat(cuerpo.lastPositionAt().toInstant())
                .isEqualTo(ahora.toInstant().truncatedTo(java.time.temporal.ChronoUnit.MICROS));
    }

    @Test
    void elRecorridoVieneOrdenadoPorHoraDelDispositivo() {
        OffsetDateTime base = OffsetDateTime.parse("2026-12-15T10:00:00Z");
        guardar(base.plusMinutes(20));
        guardar(base);
        guardar(base.plusMinutes(10));

        TrackResponse cuerpo =
                get(
                                "/vehicles/"
                                        + vehiculo
                                        + "/track?from=2026-12-15T09:00:00Z&to=2026-12-15T11:00:00Z",
                                token)
                        .expectStatus()
                        .isOk()
                        .expectBody(TrackResponse.class)
                        .returnResult()
                        .getResponseBody();

        List<OffsetDateTime> horas = cuerpo.points().stream().map(TrackPoint::ts).toList();
        assertThat(horas).hasSize(3).isSorted();
    }

    @Test
    void sinTelemetriaDa200ConPolilineaVacia() {
        get("/vehicles/" + vehiculo + "/track", token)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.points")
                .isEmpty();
        get("/vehicles/" + vehiculo + "/detail", token)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.lastPositionAt")
                .doesNotExist();
    }

    @Test
    void sinRangoCubreLasUltimasDosHoras() {
        TrackResponse cuerpo =
                get("/vehicles/" + vehiculo + "/track", token)
                        .expectStatus()
                        .isOk()
                        .expectBody(TrackResponse.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(Duration.between(cuerpo.from(), cuerpo.to())).isEqualTo(Duration.ofHours(2));
    }

    @Test
    void rangoInvertidoDa422YVehiculoInexistente404() {
        get(
                        "/vehicles/"
                                + vehiculo
                                + "/track?from=2026-12-15T11:00:00Z&to=2026-12-15T10:00:00Z",
                        token)
                .expectStatus()
                .isEqualTo(422);
        UUID inexistente = UUID.randomUUID();
        for (String ruta : List.of("detail", "track", "alerts")) {
            get("/vehicles/" + inexistente + "/" + ruta, token).expectStatus().isNotFound();
        }
    }

    @Test
    void losTresRolesVenLoMismo() {
        guardar(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(10));
        List<EnumSet<Permission>> roles =
                List.of(
                        EnumSet.of(Permission.VER_OPERACION, Permission.GESTIONAR_USUARIOS),
                        EnumSet.of(Permission.VER_OPERACION, Permission.GESTIONAR_ENTREGAS),
                        EnumSet.of(Permission.VER_OPERACION));

        List<String> cuerpos =
                roles.stream()
                        .map(
                                permisos ->
                                        get(
                                                        "/vehicles/" + vehiculo + "/detail",
                                                        tokens.con(permisos))
                                                .expectStatus()
                                                .isOk()
                                                .expectBody(String.class)
                                                .returnResult()
                                                .getResponseBody())
                        .toList();

        assertThat(cuerpos).hasSize(3).containsOnly(cuerpos.get(0));
    }

    @Test
    void sinSesionDa401() {
        WebTestClient anonimo =
                client.mutate().defaultHeaders(c -> c.remove(HttpHeaders.AUTHORIZATION)).build();
        for (String ruta : List.of("detail", "track", "alerts")) {
            anonimo.get()
                    .uri("/vehicles/" + vehiculo + "/" + ruta)
                    .exchange()
                    .expectStatus()
                    .isUnauthorized();
        }
    }

    @Test
    void unRangoDeMasDeVeinticuatroHorasDa422() {
        get(
                        "/vehicles/"
                                + vehiculo
                                + "/track?from=2026-12-14T09:00:00Z&to=2026-12-15T11:00:00Z",
                        token)
                .expectStatus()
                .isEqualTo(422);
    }

    @Test
    void laRespuestaTraeTruncatedYOriginalPoints() {
        OffsetDateTime base = OffsetDateTime.parse("2026-12-15T10:00:00Z");
        guardar(base);
        guardar(base.plusMinutes(1));

        get(
                        "/vehicles/"
                                + vehiculo
                                + "/track?from=2026-12-15T09:00:00Z&to=2026-12-15T11:00:00Z",
                        token)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.truncated")
                .isEqualTo(false)
                .jsonPath("$.originalPoints")
                .isEqualTo(2);
    }
}
