package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** GET /kpis por HTTP, con Postgres y Redis reales. */
@Import({TestcontainersConfiguration.class, RedisDePrueba.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class KpiControllerTests {

    private static final String DESDE = "2026-12-15T00:00:00Z";
    private static final String HASTA = "2026-12-16T00:00:00Z";
    private static final OffsetDateTime BASE = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ReactiveStringRedisTemplate redis;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
        redis.execute(conexion -> conexion.serverCommands().flushAll()).blockLast();
    }

    private WebTestClient.ResponseSpec pedir(String desde, String hasta) {
        return client.get()
                .uri(
                        u ->
                                u.path("/kpis")
                                        .queryParam("desde", desde)
                                        .queryParam("hasta", hasta)
                                        .build())
                .exchange();
    }

    private void datosConocidos() {
        UUID ubicacion =
                db.sql(
                                "INSERT INTO location (name, lat, lon) VALUES ('Bodega', 4.7,"
                                        + " -74.0) RETURNING id")
                        .map((fila, meta) -> fila.get("id", UUID.class))
                        .one()
                        .block();
        // Dos entregas cerradas, una a tiempo y una tarde.
        for (int minutosTarde : new int[] {-5, 20}) {
            db.sql(
                            """
                            INSERT INTO delivery (origin_location_id, destination_location_id,
                                                  planned_start, planned_end, status, actual_arrival_at)
                            VALUES (:loc, :loc, :inicio, :fin, 'DELIVERED', :llegada)
                            """)
                    .bind("loc", ubicacion)
                    .bind("inicio", BASE.minusHours(2))
                    .bind("fin", BASE)
                    .bind("llegada", BASE.plusMinutes(minutosTarde))
                    .fetch()
                    .rowsUpdated()
                    .block();
        }
        // Cuatro vehículos: uno ACTIVE, uno IDLE, uno retirado y uno con la parada de un minuto.
        UUID parado = null;
        String[][] flota = {{"CTL001", "ACTIVE"}, {"CTL002", "IDLE"}, {"CTL003", "DECOMMISSIONED"}};
        for (String[] v : flota) {
            db.sql("INSERT INTO vehicle (plate, type, status) VALUES (:p, 'VAN', :s)")
                    .bind("p", v[0])
                    .bind("s", v[1])
                    .fetch()
                    .rowsUpdated()
                    .block();
        }
        parado =
                db.sql("SELECT id FROM vehicle WHERE plate = 'CTL001'")
                        .map((fila, meta) -> fila.get("id", UUID.class))
                        .one()
                        .block();
        for (int[] lectura : new int[][] {{0, 0}, {60, 50}}) {
            db.sql(
                            "INSERT INTO position (vehicle_id, ts, lat, lon, speed_kmh)"
                                    + " VALUES (:v, :ts, 4.7, -74.0, :vel)")
                    .bind("v", parado)
                    .bind("ts", BASE.plusSeconds(lectura[0]))
                    .bind("vel", java.math.BigDecimal.valueOf(lectura[1]))
                    .fetch()
                    .rowsUpdated()
                    .block();
        }
    }

    @Test
    void sinSesionDa401() {
        client.mutate()
                .defaultHeaders(cabeceras -> cabeceras.remove(HttpHeaders.AUTHORIZATION))
                .build()
                .get()
                .uri(
                        u ->
                                u.path("/kpis")
                                        .queryParam("desde", DESDE)
                                        .queryParam("hasta", HASTA)
                                        .build())
                .exchange()
                .expectStatus()
                .isUnauthorized();
    }

    @Test
    void devuelveLosCuatroKpis() {
        datosConocidos();

        pedir(DESDE, HASTA)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.entregasATiempo")
                .isEqualTo(50.0)
                .jsonPath("$.entregasCerradas")
                .isEqualTo(2)
                .jsonPath("$.kmRecorridos")
                .isEqualTo(0.0)
                .jsonPath("$.minutosDetenido")
                .isEqualTo(1)
                .jsonPath("$.vehiculosEnUso")
                .isEqualTo(1)
                .jsonPath("$.vehiculosOperativos")
                .isEqualTo(2)
                .jsonPath("$.utilizacion")
                .isEqualTo(50.0);
    }

    @Test
    void dosPeticionesSeguidasDanLoMismo() {
        datosConocidos();

        String primera =
                pedir(DESDE, HASTA)
                        .expectStatus()
                        .isOk()
                        .expectBody(String.class)
                        .returnResult()
                        .getResponseBody();
        String segunda =
                pedir(DESDE, HASTA)
                        .expectStatus()
                        .isOk()
                        .expectBody(String.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(segunda).isEqualTo(primera);
    }

    @Test
    void rangoAlRevesDa422() {
        pedir(HASTA, DESDE).expectStatus().isEqualTo(422);
    }

    @Test
    void sinRangoUsaElDiaOperativoActual() {
        client.get().uri("/kpis").exchange().expectStatus().isOk();
    }

    @Test
    void rangoMayorAlMaximoDa422() {
        pedir("2026-10-01T00:00:00Z", "2026-12-01T00:00:00Z").expectStatus().isEqualTo(422);
    }
}
