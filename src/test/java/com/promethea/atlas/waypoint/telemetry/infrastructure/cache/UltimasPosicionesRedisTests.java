package com.promethea.atlas.waypoint.telemetry.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.telemetry.application.UltimaPosicion;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;

/** El adaptador contra un Redis real, con un TTL de 2 segundos para ver la expiración. */
@Import({TestcontainersConfiguration.class, RedisDePrueba.class})
@SpringBootTest(properties = "waypoint.telemetry.ttl-ultima-posicion=2s")
class UltimasPosicionesRedisTests {

    @Autowired UltimasPosicionesRedis adaptador;
    @Autowired ReactiveStringRedisTemplate redis;

    @BeforeEach
    void vaciarRedis() {
        redis.execute(conexion -> conexion.serverCommands().flushAll()).blockLast();
    }

    private static UltimaPosicion completa() {
        return new UltimaPosicion(
                UUID.randomUUID(),
                OffsetDateTime.parse("2026-12-15T10:00:00Z"),
                new BigDecimal("-12.050000"),
                new BigDecimal("-77.040000"),
                new BigDecimal("40.5"),
                (short) 90);
    }

    private static UltimaPosicion sinVelocidadNiRumbo() {
        return new UltimaPosicion(
                UUID.randomUUID(),
                OffsetDateTime.parse("2026-12-15T10:01:00-05:00"),
                new BigDecimal("4.710000"),
                new BigDecimal("-74.070000"),
                null,
                null);
    }

    @Test
    void guardaYLeeLasMismas() {
        UltimaPosicion a = completa();
        UltimaPosicion b = sinVelocidadNiRumbo();

        adaptador.guardarTodas(List.of(a, b)).block();

        assertThat(adaptador.todas().collectList().block()).containsExactlyInAnyOrder(a, b);
    }

    @Test
    void laExpiradaNoAparece() throws InterruptedException {
        adaptador.guardarTodas(List.of(completa())).block();

        Thread.sleep(3000);

        assertThat(adaptador.todas().collectList().block()).isEmpty();
    }

    @Test
    void cadaClaveLlevaElTtl() {
        UltimaPosicion posicion = completa();

        adaptador.guardarTodas(List.of(posicion)).block();

        Duration restante =
                redis.getExpire(UltimasPosicionesRedis.clave(posicion.vehicleId())).block();
        assertThat(restante).isPositive().isLessThanOrEqualTo(Duration.ofSeconds(2));
    }

    @Test
    void unaMasViejaNoPisaLaGuardada() {
        UltimaPosicion base = completa();
        UltimaPosicion nueva =
                new UltimaPosicion(
                        base.vehicleId(),
                        OffsetDateTime.parse("2026-12-15T10:05:00Z"),
                        base.lat(),
                        base.lon(),
                        base.speedKmh(),
                        base.headingDeg());

        assertThat(adaptador.guardarSiEsMasNueva(nueva).block()).isTrue();
        assertThat(adaptador.guardarSiEsMasNueva(base).block()).isFalse();
        assertThat(adaptador.todas().collectList().block()).containsExactly(nueva);
    }
}
