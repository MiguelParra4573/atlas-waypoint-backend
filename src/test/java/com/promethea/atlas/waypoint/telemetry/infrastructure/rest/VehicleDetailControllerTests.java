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
        assertThat(cuerpo.type()).isEqualTo("VAN");
        assertThat(cuerpo.typeName()).isEqualTo("Furgoneta");
        assertThat(cuerpo.speedLimitKmh()).isEqualTo(90);
        assertThat(cuerpo.speedLimitZone()).isNull();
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
                .isEmpty()
                .jsonPath("$.distanceKm")
                .isEqualTo(0.0)
                .jsonPath("$.gaps")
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

    /** Cuatro alertas: tres abiertas (una reconocida) y una resuelta, de la A a la D. */
    private List<String> historial() {
        return List.of(
                alerta("SPEEDING", "ACTIVE", 0),
                alerta("LONG_STOP", "ACKNOWLEDGED", 1),
                alerta("NO_SIGNAL", "RESOLVED", 2),
                alerta("GEOFENCE_EXIT", "ACTIVE", 3));
    }

    private String alerta(String tipo, String estado, int minuto) {
        return db.sql(
                        "INSERT INTO alert (vehicle_id, type, severity, status, triggered_at)"
                                + " VALUES (:v, :tipo, 'LOW', :estado, :momento) RETURNING id")
                .bind("v", vehiculo)
                .bind("tipo", tipo)
                .bind("estado", estado)
                .bind("momento", OffsetDateTime.parse("2026-12-15T10:00:00Z").plusMinutes(minuto))
                .map(fila -> fila.get("id", UUID.class).toString())
                .one()
                .block();
    }

    private WebTestClient.BodyContentSpec alertas(String parametros) {
        return get("/vehicles/" + vehiculo + "/alerts" + parametros, token)
                .expectStatus()
                .isOk()
                .expectBody();
    }

    private void esperarIds(WebTestClient.BodyContentSpec cuerpo, String base, String... ids) {
        cuerpo.jsonPath(base + ".length()").isEqualTo(ids.length);
        for (int i = 0; i < ids.length; i++) {
            cuerpo.jsonPath(base + "[" + i + "].id").isEqualTo(ids[i]);
        }
    }

    @Test
    void sinPageNiSizeElHistorialEsLaListaCompletaYStatusLaFiltra() {
        List<String> ids = historial();
        String a = ids.get(0);
        String b = ids.get(1);
        String c = ids.get(2);
        String d = ids.get(3);

        esperarIds(alertas(""), "$", d, c, b, a);
        esperarIds(alertas("?status="), "$", d, c, b, a);
        esperarIds(alertas("?status=OPEN"), "$", d, b, a);
        esperarIds(alertas("?status=ACTIVE"), "$", d, a);
        esperarIds(alertas("?status=ACKNOWLEDGED"), "$", b);
        esperarIds(alertas("?status=RESOLVED"), "$", c);
    }

    @Test
    void conPageOSizeElHistorialVienePaginado() {
        List<String> ids = historial();
        String a = ids.get(0);
        String b = ids.get(1);
        String c = ids.get(2);
        String d = ids.get(3);

        var primera = alertas("?size=3");
        primera.jsonPath("$.page").isEqualTo(0);
        primera.jsonPath("$.size").isEqualTo(3);
        primera.jsonPath("$.total").isEqualTo(4);
        esperarIds(primera, "$.items", d, c, b);
        esperarIds(alertas("?page=1&size=3"), "$.items", a);

        var soloPage = alertas("?page=0");
        soloPage.jsonPath("$.size").isEqualTo(50);
        esperarIds(soloPage, "$.items", d, c, b, a);

        var abiertas = alertas("?page=1&size=2&status=OPEN");
        abiertas.jsonPath("$.total").isEqualTo(3);
        esperarIds(abiertas, "$.items", a);

        var fuera = alertas("?page=7&size=2");
        fuera.jsonPath("$.total").isEqualTo(4);
        fuera.jsonPath("$.items").isEmpty();
    }

    @Test
    void unStatusInvalidoDa422YElVehiculoInexistente404TambienPaginado() {
        for (String parametros : List.of("?status=TODAS", "?status=open&page=0")) {
            get("/vehicles/" + vehiculo + "/alerts" + parametros, token)
                    .expectStatus()
                    .isEqualTo(422)
                    .expectBody()
                    .jsonPath("$.field")
                    .isEqualTo("status")
                    .jsonPath("$.detail")
                    .isEqualTo("El filtro de estado no es válido.");
        }
        get("/vehicles/" + UUID.randomUUID() + "/alerts?page=0", token).expectStatus().isNotFound();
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

    private void guardarEn(String ts, String lat) {
        posiciones
                .save(
                        Position.deTelemetria(
                                vehiculo,
                                OffsetDateTime.parse(ts),
                                new BigDecimal(lat),
                                new BigDecimal("-74.070000"),
                                new BigDecimal("30.0"),
                                (short) 0))
                .block();
    }

    @Test
    void unDiaLocalCompletoTraeDistanciaYCortesSinTocarLoDemas() {
        guardarEn("2026-12-15T00:00:00-05:00", "4.000000");
        guardarEn("2026-12-15T00:01:00-05:00", "4.010000");
        guardarEn("2026-12-15T23:59:00-05:00", "4.050000");

        String dia =
                "/vehicles/"
                        + vehiculo
                        + "/track?from=2026-12-15T00:00:00-05:00&to=2026-12-16T00:00:00-05:00";

        TrackGap corte =
                get(dia, token)
                        .expectStatus()
                        .isOk()
                        .expectBody(TrackResponse.class)
                        .returnResult()
                        .getResponseBody()
                        .gaps()
                        .getFirst();
        assertThat(corte.from().toInstant())
                .isEqualTo(OffsetDateTime.parse("2026-12-15T00:01:00-05:00").toInstant());
        assertThat(corte.to().toInstant())
                .isEqualTo(OffsetDateTime.parse("2026-12-15T23:59:00-05:00").toInstant());

        get(dia, token)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.from")
                .exists()
                .jsonPath("$.to")
                .exists()
                .jsonPath("$.points.length()")
                .isEqualTo(3)
                .jsonPath("$.points[0].speedKmh")
                .isEqualTo(30.0)
                .jsonPath("$.truncated")
                .isEqualTo(false)
                .jsonPath("$.originalPoints")
                .isEqualTo(3)
                .jsonPath("$.distanceKm")
                .isEqualTo(1.1)
                .jsonPath("$.gaps.length()")
                .isEqualTo(1);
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
