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

/** La 022 sobre una base con alertas, y su rollback con alertas de pico y placa. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MigracionPicoYPlacaTests {

    private static final String BASE = "migracion_022";

    private static final String REGLAS =
            "SELECT concat_ws('|', type, enabled, severity) FROM alert_rule_config ORDER BY type";

    private static final String ALERTA =
            "INSERT INTO alert (vehicle_id, type, severity) SELECT id, '%s', 'LOW' FROM vehicle";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void conservaLosDatosSiembraLaReglaApagadaYSeDeshaceConAlertas() throws Exception {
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
            if (nombre.startsWith("022-")) {
                propios += cuantos;
            } else if (nombre.compareTo("022-") < 0) {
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
            ejecutar(url, "INSERT INTO vehicle (plate, type) VALUES ('PBA1231', 'VAN')");
            ejecutar(url, ALERTA.formatted("SPEEDING"));
            List<String> antes = leer(url, REGLAS);
            assertThat(antes).hasSize(5);

            liquibase.update(propios, "");

            assertThat(leer(url, REGLAS)).hasSize(6).containsAll(antes);
            assertThat(leer(url, REGLAS)).contains("PICO_Y_PLACA|f|MEDIUM");
            assertThat(
                            leer(
                                    url,
                                    "SELECT concat(start_time, '-', end_time) FROM"
                                            + " pico_placa_time_range ORDER BY 1"))
                    .containsExactly("06:00:00-09:30:00", "16:00:00-20:00:00");
            assertThat(
                            leer(
                                    url,
                                    "SELECT concat(day_of_week, ':', string_agg(digit::text, ','"
                                            + " ORDER BY digit)) FROM pico_placa_digit GROUP BY"
                                            + " day_of_week ORDER BY day_of_week"))
                    .containsExactly("1:1,2", "2:3,4", "3:5,6", "4:7,8", "5:0,9");
            assertThat(leer(url, "SELECT count(*) FROM pico_placa_excluded_type"))
                    .containsExactly("0");
            assertThatThrownBy(
                            () ->
                                    ejecutar(
                                            url,
                                            "UPDATE alert_rule_config SET enabled = true WHERE"
                                                    + " type = 'PICO_Y_PLACA'"))
                    .hasMessageContaining("ck_alert_rule_config_pico_activa");
            ejecutar(url, ALERTA.formatted("PICO_Y_PLACA"));

            liquibase.rollback(propios, "");

            assertThat(leer(url, REGLAS)).isEqualTo(antes);
            assertThat(leer(url, "SELECT type FROM alert")).containsExactly("SPEEDING");
            assertThat(leer(url, "SELECT to_regclass('pico_placa_digit') IS NULL"))
                    .containsExactly("t");
            assertThatThrownBy(() -> ejecutar(url, ALERTA.formatted("PICO_Y_PLACA")))
                    .hasMessageContaining("ck_alert_type");

            liquibase.update(propios, "");

            assertThat(leer(url, REGLAS)).hasSize(6);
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
