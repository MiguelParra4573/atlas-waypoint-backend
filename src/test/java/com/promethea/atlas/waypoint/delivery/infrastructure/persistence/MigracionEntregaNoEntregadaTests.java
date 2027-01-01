package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** La 033 sobre una base con entregas en todos los estados anteriores, y su rollback. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MigracionEntregaNoEntregadaTests {

    private static final String BASE = "migracion_033";

    private static final String ENTREGAS =
            "SELECT concat_ws('|', status, planned_start = '2026-12-01T08:00:00Z',"
                    + " updated_at = '2026-12-01T00:00:00Z') FROM delivery ORDER BY status";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void admiteElEstadoNuevoConMotivoSinTocarLasFilasQueYaHabia() throws Exception {
        int previos = 0;
        int propios = 0;
        for (Resource archivo :
                new PathMatchingResourcePatternResolver()
                        .getResources("classpath:db/changelog/changes/*.yaml")) {
            String nombre = Objects.requireNonNull(archivo.getFilename());
            int cuantos =
                    archivo.getContentAsString(StandardCharsets.UTF_8)
                                    .split("- changeSet:", -1)
                                    .length
                            - 1;
            if (nombre.startsWith("033-")) {
                propios += cuantos;
            } else if (nombre.compareTo("033-") < 0) {
                previos += cuantos;
            }
        }
        cambiar(previos, propios);
    }

    private void cambiar(int previos, int propios) throws Exception {
        ejecutar(postgres.getJdbcUrl(), "DROP DATABASE IF EXISTS " + BASE);
        ejecutar(postgres.getJdbcUrl(), "CREATE DATABASE " + BASE);
        String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + BASE);

        try (Connection conexion = conectar(url);
                Liquibase liquibase =
                        new Liquibase(
                                "db/changelog/db.changelog-master.yaml",
                                new ClassLoaderResourceAccessor(),
                                DatabaseFactory.getInstance()
                                        .findCorrectDatabaseImplementation(
                                                new JdbcConnection(conexion)))) {
            liquibase.update(previos, "");
            ejecutar(
                    url,
                    "INSERT INTO location (name, lat, lon) VALUES ('Bodega', 4.7, -74.0),"
                            + " ('Cliente', 4.8, -74.1)");
            ejecutar(
                    url,
                    "INSERT INTO delivery (origin_location_id, destination_location_id,"
                            + " planned_start, planned_end, status, updated_at) SELECT o.id, d.id,"
                            + " '2026-12-01T08:00:00Z', '2026-12-01T10:00:00Z', e.estado,"
                            + " '2026-12-01T00:00:00Z' FROM location o, location d,"
                            + " (VALUES ('PENDING'), ('IN_TRANSIT'), ('DELAYED'), ('DELIVERED'))"
                            + " AS e(estado) WHERE o.name = 'Bodega' AND d.name = 'Cliente'");
            List<String> antes =
                    List.of("DELAYED|t|t", "DELIVERED|t|t", "IN_TRANSIT|t|t", "PENDING|t|t");

            liquibase.update(propios, "");

            assertThat(leer(url, ENTREGAS)).isEqualTo(antes);
            assertThat(leer(url, "SELECT count(*) FROM delivery WHERE failure_reason IS NULL"))
                    .containsExactly("4");

            liquibase.rollback(propios, "");

            assertThat(leer(url, ENTREGAS)).isEqualTo(antes);
            assertThatThrownBy(() -> ejecutar(url, "UPDATE delivery SET status = 'NOT_DELIVERED'"))
                    .hasMessageContaining("ck_delivery_status");

            liquibase.update(propios, "");

            assertThatThrownBy(() -> ejecutar(url, "UPDATE delivery SET status = 'NOT_DELIVERED'"))
                    .hasMessageContaining("ck_delivery_failure_status");
            assertThatThrownBy(
                            () -> ejecutar(url, "UPDATE delivery SET failure_reason = 'REJECTED'"))
                    .hasMessageContaining("ck_delivery_failure_status");
            assertThatThrownBy(
                            () ->
                                    ejecutar(
                                            url,
                                            "UPDATE delivery SET status = 'NOT_DELIVERED',"
                                                    + " failure_reason = 'OTRO'"))
                    .hasMessageContaining("ck_delivery_failure_reason");
            ejecutar(
                    url,
                    "UPDATE delivery SET status = 'NOT_DELIVERED', failure_reason = 'NOT_LOADED'"
                            + " WHERE status = 'PENDING'");
        }
    }

    private Connection conectar(String url) throws SQLException {
        return DriverManager.getConnection(url, postgres.getUsername(), postgres.getPassword());
    }

    private void ejecutar(String url, String sql) throws SQLException {
        try (Connection conexion = conectar(url);
                Statement sentencia = conexion.createStatement()) {
            sentencia.execute(sql);
        }
    }

    private List<String> leer(String url, String sql) throws SQLException {
        try (Connection conexion = conectar(url);
                Statement sentencia = conexion.createStatement();
                ResultSet filas = sentencia.executeQuery(sql)) {
            var valores = new ArrayList<String>();
            while (filas.next()) {
                valores.add(filas.getString(1));
            }
            return valores;
        }
    }
}
