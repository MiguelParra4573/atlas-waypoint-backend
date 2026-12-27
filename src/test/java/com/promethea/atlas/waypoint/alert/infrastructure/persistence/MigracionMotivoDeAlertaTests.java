package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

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

/** La 026 sobre una base con alertas de vehículos activos y dados de baja, y su rollback. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MigracionMotivoDeAlertaTests {

    private static final String BASE = "migracion_026";

    private static final String ALERTAS =
            "SELECT concat_ws('|', v.plate, a.type, a.status, a.resolved_at IS NOT NULL) FROM alert"
                    + " a JOIN vehicle v ON v.id = a.vehicle_id ORDER BY v.plate, a.type, a.status";

    private static final String ALERTA =
            "INSERT INTO alert (vehicle_id, type, severity, status, resolved_at) SELECT id, '%s',"
                    + " 'LOW', '%s', %s FROM vehicle WHERE plate = '%s'";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void cierraLasDeVehiculosDeBajaSinBorrarNiTocarLasDemas() throws Exception {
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
            if (nombre.startsWith("026-")) {
                propios += cuantos;
            } else if (nombre.compareTo("026-") < 0) {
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
                    "INSERT INTO vehicle (plate, type, status) VALUES ('PBA0001', 'VAN', 'IDLE'),"
                            + " ('PBA0002', 'VAN', 'DECOMMISSIONED')");
            ejecutar(url, ALERTA.formatted("SPEEDING", "ACTIVE", "NULL", "PBA0001"));
            ejecutar(url, ALERTA.formatted("SPEEDING", "ACTIVE", "NULL", "PBA0002"));
            ejecutar(url, ALERTA.formatted("LONG_STOP", "ACKNOWLEDGED", "NULL", "PBA0002"));
            ejecutar(
                    url,
                    ALERTA.formatted("NO_SIGNAL", "RESOLVED", "'2026-01-01T00:00:00Z'", "PBA0002"));

            liquibase.update(propios, "");

            List<String> esperadas =
                    List.of(
                            "PBA0001|SPEEDING|ACTIVE|f",
                            "PBA0002|LONG_STOP|RESOLVED|t",
                            "PBA0002|NO_SIGNAL|RESOLVED|t",
                            "PBA0002|SPEEDING|RESOLVED|t");
            assertThat(leer(url, ALERTAS)).isEqualTo(esperadas);
            assertThat(
                            leer(
                                    url,
                                    "SELECT count(*) FROM alert WHERE resolved_at ="
                                            + " '2026-01-01T00:00:00Z'"))
                    .containsExactly("1");
            assertThat(
                            leer(
                                    url,
                                    "SELECT count(*) FROM alert WHERE num_nonnulls(measured_value,"
                                            + " threshold_value, zone_name, lat, lon) = 0"))
                    .containsExactly("4");
            assertThatThrownBy(() -> ejecutar(url, "UPDATE alert SET lat = -0.18"))
                    .hasMessageContaining("ck_alert_posicion");
            assertThatThrownBy(() -> ejecutar(url, "UPDATE alert SET lon = -78.48"))
                    .hasMessageContaining("ck_alert_posicion");

            liquibase.rollback(propios, "");

            assertThat(leer(url, ALERTAS)).isEqualTo(esperadas);
            assertThatThrownBy(() -> ejecutar(url, "UPDATE alert SET lat = -0.18"))
                    .hasMessageContaining("lat");

            liquibase.update(propios, "");

            assertThat(leer(url, ALERTAS)).isEqualTo(esperadas);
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
