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

/** La 035 sobre una base con puntos y entregas, lo que impide la base, y su rollback. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MigracionJornadaTests {

    private static final String BASE = "migracion_035";

    private static final String ENTREGAS =
            "SELECT concat_ws('|', status, planned_start = '2026-12-01T08:00:00Z',"
                    + " updated_at = '2026-12-01T00:00:00Z') FROM delivery ORDER BY status";

    private static final String JORNADA =
            "INSERT INTO workday (vehicle_id, work_date, center_id, origin_location_id,"
                    + " departure_at, return_limit_at, service_minutes) SELECT v.id, '2027-01-04',"
                    + " c.id, l.id, '2027-01-04T14:00:00Z', '2027-01-04T22:00:00Z', 5 FROM vehicle"
                    + " v, distribution_center c, location l WHERE l.name = 'Bodega'";

    private static final String PAQUETE =
            "INSERT INTO delivery (origin_location_id, destination_location_id, planned_start,"
                    + " planned_end, cargo_kg, package_code, attempt, recipient) SELECT o.id, d.id,"
                    + " '2027-01-04T14:00:00Z', '2027-01-04T22:00:00Z', 10, 'P1', %s, 'Ana' FROM"
                    + " location o, location d WHERE o.name = 'Bodega' AND d.name = 'Cliente'";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void creaLaJornadaSinTocarLasFilasQueYaHabia() throws Exception {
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
            if (nombre.startsWith("035-")) {
                propios += cuantos;
            } else if (nombre.compareTo("035-") < 0) {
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
            ejecutar(url, "INSERT INTO vehicle (plate, type) VALUES ('MIG001', 'VAN')");
            ejecutar(
                    url,
                    "INSERT INTO distribution_center (name, lat, lon) VALUES ('Centro', -0.1,"
                            + " -78.5)");
            List<String> antes =
                    List.of("DELAYED|t|t", "DELIVERED|t|t", "IN_TRANSIT|t|t", "PENDING|t|t");

            liquibase.update(propios, "");

            assertThat(leer(url, ENTREGAS)).isEqualTo(antes);
            assertThat(
                            leer(
                                    url,
                                    "SELECT count(*) FROM delivery WHERE num_nonnulls(package_code,"
                                        + " workday_id, attempt, recipient) = 0 AND NOT loaded"))
                    .containsExactly("4");
            assertThat(leer(url, "SELECT count(*) FROM location WHERE reusable"))
                    .containsExactly("2");

            liquibase.rollback(propios, "");

            assertThat(leer(url, ENTREGAS)).isEqualTo(antes);
            assertThat(leer(url, "SELECT to_regclass('workday') IS NULL")).containsExactly("t");

            liquibase.update(propios, "");

            ejecutar(url, JORNADA);
            falla(url, JORNADA, "uq_workday_vehicle_date");
            falla(url, "UPDATE workday SET status = 'OTRO'", "ck_workday_status");
            falla(url, "UPDATE workday SET status = 'IN_PROGRESS'", "ck_workday_departed");
            falla(url, "UPDATE workday SET closed_at = now()", "ck_workday_closed");
            falla(url, "UPDATE workday SET return_polyline = 'x'", "ck_workday_route");
            falla(url, "UPDATE workday SET return_limit_at = departure_at", "ck_workday_hours");
            falla(
                    url,
                    "UPDATE delivery SET recipient = 'Ana' WHERE status = 'PENDING'",
                    "ck_delivery_package");
            falla(url, PAQUETE.formatted("0"), "ck_delivery_package");
            ejecutar(url, PAQUETE.formatted("1"));
            falla(url, PAQUETE.formatted("1"), "uq_delivery_package");
            falla(url, PAQUETE.formatted("2"), "uq_delivery_package_current");
            falla(
                    url,
                    "UPDATE delivery SET workday_id = (SELECT id FROM workday) WHERE package_code ="
                            + " 'P1'",
                    "ck_delivery_workday");

            assertThatThrownBy(() -> liquibase.rollback(propios, ""))
                    .hasStackTraceContaining("Hay paquetes guardados");
            assertThat(
                            leer(
                                    url,
                                    "SELECT package_code FROM delivery WHERE package_code IS NOT"
                                            + " NULL"))
                    .containsExactly("P1");
        }
    }

    private void falla(String url, String sql, String restriccion) {
        assertThatThrownBy(() -> ejecutar(url, sql)).hasMessageContaining(restriccion);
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
