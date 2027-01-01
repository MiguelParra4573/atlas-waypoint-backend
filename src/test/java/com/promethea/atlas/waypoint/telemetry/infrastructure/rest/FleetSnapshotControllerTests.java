package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.alert.application.LimiteEnPunto;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.telemetry.application.MarcadorDeFlota;
import com.promethea.atlas.waypoint.telemetry.application.UltimaPosicion;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.infrastructure.cache.UltimasPosicionesRedis;
import com.promethea.atlas.waypoint.telemetry.infrastructure.persistence.PositionRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.reactive.server.WebTestClient;

/** GET /fleet/snapshot por HTTP, con Postgres y Redis reales. */
@Import({TestcontainersConfiguration.class, RedisDePrueba.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class FleetSnapshotControllerTests {

    private static final OffsetDateTime BASE = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired UltimasPosicionesRedis cache;
    @Autowired ReactiveStringRedisTemplate redis;
    @Autowired DatabaseCleaner limpiador;
    @Autowired VehicleRepository vehiculos;
    @Autowired PositionRepository posiciones;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
        redis.execute(conexion -> conexion.serverCommands().flushAll()).blockLast();
    }

    private static UltimaPosicion posicion(int minuto) {
        return new UltimaPosicion(
                UUID.randomUUID(),
                BASE.plusMinutes(minuto),
                new BigDecimal("4.710000"),
                new BigDecimal("-74.070000"),
                new BigDecimal("30.0"),
                (short) 90);
    }

    private List<UltimaPosicionResponse> pedir(String token) {
        return client.get()
                .uri("/fleet/snapshot")
                .headers(cabeceras -> cabeceras.setBearerAuth(token))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBodyList(UltimaPosicionResponse.class)
                .returnResult()
                .getResponseBody();
    }

    @Test
    void sinTokenDa401SinDatos() {
        cache.guardarTodas(List.of(posicion(0))).block();

        String cuerpo =
                client.mutate()
                        .defaultHeaders(cabeceras -> cabeceras.remove(HttpHeaders.AUTHORIZATION))
                        .build()
                        .get()
                        .uri("/fleet/snapshot")
                        .exchange()
                        .expectStatus()
                        .isUnauthorized()
                        .expectBody(String.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(cuerpo).doesNotContain("vehicleId");
    }

    @Test
    void losTresRolesVenElMismoSnapshot() {
        List<UltimaPosicion> guardadas = List.of(posicion(0), posicion(1));
        cache.guardarTodas(guardadas).block();
        List<UltimaPosicionResponse> esperadas =
                guardadas.stream()
                        .map(
                                p ->
                                        UltimaPosicionResponse.desde(
                                                new MarcadorDeFlota(
                                                        p,
                                                        null,
                                                        null,
                                                        new LimiteEnPunto(90, null, false))))
                        .toList();

        for (int vez = 0; vez < 3; vez++) {
            assertThat(pedir(tokens.con(EnumSet.of(Permission.VER_OPERACION))))
                    .containsExactlyInAnyOrderElementsOf(esperadas);
        }
    }

    @Test
    void redisVacioReconstruyeYLuegoVaRapido() {
        VehicleRow vehiculo = vehiculos.save(VehicleRows.nueva("SNP001", "VAN", 1000)).block();
        for (int minuto : new int[] {1, 7}) {
            posiciones
                    .save(
                            Position.deTelemetria(
                                    vehiculo.id(),
                                    BASE.plusMinutes(minuto),
                                    new BigDecimal("4.710000"),
                                    new BigDecimal("-74.070000"),
                                    new BigDecimal("30.0"),
                                    (short) 90))
                    .block();
        }
        String token = tokens.con(EnumSet.of(Permission.VER_OPERACION));

        List<UltimaPosicionResponse> primera = pedir(token);

        assertThat(redis.hasKey("vehicle:" + vehiculo.id() + ":last").block()).isTrue();
        List<UltimaPosicionResponse> segunda = pedir(token);
        for (List<UltimaPosicionResponse> respuesta : List.of(primera, segunda)) {
            assertThat(respuesta).hasSize(1);
            assertThat(respuesta.get(0).ts().toInstant())
                    .isEqualTo(BASE.plusMinutes(7).toInstant());
            assertThat(respuesta.get(0).plate()).isEqualTo("SNP001");
            assertThat(respuesta.get(0).status()).isEqualTo(vehiculo.status().name());
        }
    }

    @Test
    void cienVehiculosEnMenosDe50ms() {
        cache.guardarTodas(IntStream.range(0, 100).mapToObj(i -> posicion(i)).toList()).block();
        String token = tokens.con(EnumSet.of(Permission.VER_OPERACION));
        assertThat(pedir(token)).hasSize(100);
        for (int vez = 0; vez < 20; vez++) {
            pedir(token);
        }

        // Solo se mide el endpoint: el cuerpo llega en bytes, sin convertirlo a objetos.
        List<Long> tiempos = new ArrayList<>();
        for (int vez = 0; vez < 20; vez++) {
            long inicio = System.nanoTime();
            client.get()
                    .uri("/fleet/snapshot")
                    .headers(cabeceras -> cabeceras.setBearerAuth(token))
                    .exchange()
                    .expectStatus()
                    .isOk()
                    .expectBody()
                    .returnResult();
            tiempos.add((System.nanoTime() - inicio) / 1_000_000);
        }

        List<Long> ordenados = tiempos.stream().sorted().toList();
        assertThat(ordenados.get(ordenados.size() / 2)).isLessThan(50L);
    }
}
