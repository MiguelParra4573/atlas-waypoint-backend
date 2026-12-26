package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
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

/** La 020 sobre una base con datos, y su rollback. Usa una base aparte dentro del contenedor. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MigracionReglasPropiasTests {

    private static final String BASE = "migracion_020";

    private static final String VALORES =
            "SELECT concat_ws('|', type, enabled, severity, lecturas_de_exceso, parada_minima_s,"
                    + " limite_global_kmh, sin_senal_s) FROM alert_rule_config"
                    + " WHERE type IS NOT NULL ORDER BY type";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void conservaLasCincoReglasYSeRevierte() throws Exception {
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
            liquibase.update(cambiosAntesDeLa020(), "");
            ejecutar(
                    url,
                    "UPDATE alert_rule_config SET severity = 'HIGH', lecturas_de_exceso = 7,"
                            + " enabled = false WHERE type = 'SPEEDING'");
            List<String> antes = leer(url, VALORES);
            assertThat(antes).hasSize(5);

            liquibase.update(1, "");

            assertThat(leer(url, VALORES)).isEqualTo(antes);
            assertThat(leer(url, "SELECT count(DISTINCT id) FROM alert_rule_config"))
                    .containsExactly("5");
            assertThat(leer(url, "SELECT count(*) FROM alert_rule_config WHERE de_fabrica"))
                    .containsExactly("5");
            assertThatThrownBy(
                            () ->
                                    ejecutar(
                                            url,
                                            "INSERT INTO alert_rule_config (type, de_fabrica,"
                                                    + " severity) VALUES ('SPEEDING', true,"
                                                    + " 'LOW')"))
                    .hasMessageContaining("uk_alert_rule_config_fabrica");
            ejecutar(
                    url,
                    "INSERT INTO alert_rule_config (type, name, severity) VALUES ('SPEEDING',"
                            + " 'Motos', 'LOW')");

            liquibase.rollback(1, "");

            assertThat(leer(url, VALORES)).isEqualTo(antes);
            assertThat(
                            leer(
                                    url,
                                    "SELECT column_name FROM information_schema.columns WHERE"
                                            + " table_name = 'alert_rule_config' AND column_name"
                                            + " IN ('id', 'name', 'de_fabrica')"))
                    .isEmpty();
            assertThat(leer(url, "SELECT to_regclass('alert_rule_vehicle_type') IS NULL"))
                    .containsExactly("t");

            liquibase.update(1, "");

            assertThat(leer(url, VALORES)).isEqualTo(antes);
        }
    }

    /** Los archivos van en orden alfabético: cuenta los changeSets previos al 020. */
    private static int cambiosAntesDeLa020() throws IOException {
        int cambios = 0;
        for (Resource archivo :
                new PathMatchingResourcePatternResolver()
                        .getResources("classpath:db/changelog/changes/*.yaml")) {
            if (String.valueOf(archivo.getFilename()).compareTo("020") < 0) {
                String texto = archivo.getContentAsString(StandardCharsets.UTF_8);
                cambios += texto.split("- changeSet:", -1).length - 1;
            }
        }
        return cambios;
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
