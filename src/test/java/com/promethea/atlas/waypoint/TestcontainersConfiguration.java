package com.promethea.atlas.waypoint;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Postgres real para las pruebas. {@code @ServiceConnection} configura R2DBC y Liquibase (JDBC)
 * contra el mismo contenedor. Importar con {@code @Import(TestcontainersConfiguration.class)}.
 *
 * <p>El contenedor es uno solo para toda la ejecución. Las pruebas de repositorio y las de la API
 * levantan contextos de Spring distintos (con y sin servidor web), y con un contenedor por contexto
 * el segundo fallaba al crearse con Podman en Windows ({@code NoHttpResponseException} sobre el
 * pipe de la API). Compartirlo evita esa segunda creación y acorta el build; {@code start()} no
 * hace nada si el contenedor ya corre, y la base se vacía con {@link DatabaseCleaner}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return POSTGRES;
    }

    @Bean
    DatabaseCleaner databaseCleaner(DatabaseClient client) {
        return new DatabaseCleaner(client);
    }
}
