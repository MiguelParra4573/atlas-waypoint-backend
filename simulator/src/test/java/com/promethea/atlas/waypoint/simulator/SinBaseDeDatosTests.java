package com.promethea.atlas.waypoint.simulator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.util.ClassUtils;

/**
 * El simulador no escribe en Postgres ni en Redis (P08, criterio 6). De Postgres solo lee la flota
 * por JDBC, con un usuario de solo lectura y la conexión read-only (G-WPT-033, opción a; lo prueba
 * FuenteDeFlotaPostgresTests). Si alguien agrega el driver reactivo o el de Redis, esta prueba lo
 * detiene.
 */
class SinBaseDeDatosTests {

    @Test
    void noHayDriverReactivoNiDeRedis() {
        assertThat(ClassUtils.isPresent("io.r2dbc.postgresql.PostgresqlConnectionFactory", null))
                .isFalse();
        assertThat(ClassUtils.isPresent("io.lettuce.core.RedisClient", null)).isFalse();
        assertThat(ClassUtils.isPresent("redis.clients.jedis.Jedis", null)).isFalse();
    }
}
