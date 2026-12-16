package com.promethea.atlas.waypoint.simulator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.util.ClassUtils;

/**
 * El simulador no puede escribir en Postgres ni en Redis (P08, criterio 6): ni siquiera tiene los
 * drivers. Si alguien agrega una de esas dependencias al pom, esta prueba lo detiene.
 */
class SinBaseDeDatosTests {

    @Test
    void noHayDriversDeBaseNiDeRedis() {
        assertThat(ClassUtils.isPresent("org.postgresql.Driver", null)).isFalse();
        assertThat(ClassUtils.isPresent("io.r2dbc.postgresql.PostgresqlConnectionFactory", null))
                .isFalse();
        assertThat(ClassUtils.isPresent("io.lettuce.core.RedisClient", null)).isFalse();
        assertThat(ClassUtils.isPresent("redis.clients.jedis.Jedis", null)).isFalse();
    }
}
