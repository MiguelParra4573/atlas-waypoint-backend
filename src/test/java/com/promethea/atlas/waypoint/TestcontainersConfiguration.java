package com.promethea.atlas.waypoint;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Postgres real para las pruebas. {@code @ServiceConnection} configura R2DBC y Liquibase (JDBC)
 * contra el mismo contenedor. Importar con {@code @Import(TestcontainersConfiguration.class)}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:16");
    }

    @Bean
    DatabaseCleaner databaseCleaner(DatabaseClient client) {
        return new DatabaseCleaner(client);
    }
}
