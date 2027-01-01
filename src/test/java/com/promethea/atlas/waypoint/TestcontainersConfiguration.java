package com.promethea.atlas.waypoint;

import com.promethea.atlas.waypoint.fleet.application.ZonasDeVehiculos;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webtestclient.autoconfigure.WebTestClientBuilderCustomizer;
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

    // Spring guarda un contexto por cada configuración de prueba distinta, y cada uno abre su
    // propio pool de R2DBC: con los 100 clientes por defecto de Postgres, la suite completa se
    // quedaba sin conexiones ("too many clients already").
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:16")
                    .withCommand("postgres", "-c", "max_connections=400");

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return POSTGRES;
    }

    @Bean
    DatabaseCleaner databaseCleaner(DatabaseClient client, ObjectProvider<ZonasDeVehiculos> zonas) {
        return new DatabaseCleaner(client, zonas);
    }

    @Bean
    TokensDePrueba tokensDePrueba(@Value("${waypoint.security.jwt-secret}") String secreto) {
        return new TokensDePrueba(secreto);
    }

    /**
     * Todo {@code WebTestClient} inyectado manda un token con todos los permisos, para que las
     * pruebas de un controlador comprueben su comportamiento y no la autorización. Esa la prueba
     * {@code AuthorizationMatrixTests}.
     */
    @Bean
    WebTestClientBuilderCustomizer tokenPorDefecto(TokensDePrueba tokens) {
        return cliente ->
                cliente.defaultHeaders(cabeceras -> cabeceras.setBearerAuth(tokens.conTodos()));
    }
}
