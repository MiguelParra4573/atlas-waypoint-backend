package com.promethea.atlas.waypoint;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Redis real para las pruebas, la misma imagen que {@code platform/compose.yaml}. Con
 * {@code @ServiceConnection(name = "redis")}, Spring Boot apunta {@code spring.data.redis.*} a él.
 * Va aparte de {@link TestcontainersConfiguration} para que solo lo levanten las pruebas que lo
 * usan: {@code @Import({TestcontainersConfiguration.class, RedisDePrueba.class})}.
 *
 * <p>Un solo contenedor para toda la ejecución, por la misma razón que el de Postgres: con Podman
 * en Windows, crear un segundo contenedor por contexto fallaba.
 */
@TestConfiguration(proxyBeanMethods = false)
public class RedisDePrueba {

    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7.4.1-alpine"))
                    .withExposedPorts(6379);

    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redis() {
        return REDIS;
    }
}
